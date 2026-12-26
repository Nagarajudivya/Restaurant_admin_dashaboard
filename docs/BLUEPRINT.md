# Restaurant QR Ordering Platform: Technical Blueprint

Scope: development and testing run entirely on the local machine first. Deployment (section 16) is designed here but not built until the application is complete.

**Contents:** 1 Overview · 2 Functional requirements · 3 Non-functional requirements · 4 Roles · 5 Workflow · 6 Architecture · 7 ER diagram · 8 Schema · 9 Backend structure · 10 Frontend structure · 11 REST API · 12 QR workflow · 13 Authentication · 14 Multi-tenancy · 15 Testing · 16 Deployment · 17 Roadmap · 18 Challenges

---

## 1. Project overview

A SaaS platform where many restaurants share one application. Each restaurant manages its own menu, tables, QR codes, staff, orders and reports. A diner scans the QR code on a table, sees the live menu in a mobile browser, orders without an account, and follows the order's status.

The QR image is the small part. The difficult parts are:

1. **Isolation:** restaurant A must never see or change restaurant B's data.
2. **Order correctness:** right prices, no duplicate orders, no illegal status changes.
3. **Public endpoints:** anyone on the internet can call the ordering API, so it must resist abuse.

### Technology choices

| Area | Choice | Reason |
|---|---|---|
| Backend | Java 17, Spring Boot 4.2, Maven | Free support for 3.5, the last 3.x line, has ended; 4.x runs on the installed Java 17 |
| Database | PostgreSQL, Flyway | Partial indexes and strong constraints are used in the design |
| Frontend | React, JavaScript, Vite, Tailwind, React Router, Axios, Context API | As specified |
| QR | ZXing `core` | Generates the QR matrix; Java itself writes the PNG and SVG |
| Test database | Testcontainers (**added**) | Tests run against real PostgreSQL; H2 does not support everything this schema uses |
| API docs | springdoc-openapi (**added**) | Keeps API documentation generated from the code |

Not used: Redis, Kafka, microservices, Redux. Nothing in the MVP needs them.

## 2. Functional requirements

| ID | Requirement | MVP |
|---|---|---|
| F1 | Owner registers with a first restaurant, logs in, logs out | Yes |
| F2 | Owner edits profile, logo, cover image, settings, opening hours | Yes |
| F3 | Owner manages categories and menu items, including image, price, veg type, availability | Yes |
| F4 | Owner manages tables | Yes |
| F5 | Owner generates (single or bulk), downloads, prints, deactivates and regenerates QR codes | Yes |
| F6 | Customer scans, browses, searches, filters veg/non-veg | Yes |
| F7 | Customer manages a cart, adds instructions, places an order | Yes |
| F8 | Customer tracks an order, and can cancel while it is `NEW` | Yes |
| F9 | Staff accept, reject and progress orders, and view history | Yes |
| F10 | Owner creates and deactivates staff accounts | Yes |
| F11 | Owner views daily, monthly, popular-item and category reports | Yes |
| F12 | Super admin lists, activates and deactivates restaurants and users, views statistics | Yes |
| F13 | Live order updates through WebSocket | Phase 18 |
| F14 | Payments, refunds, webhooks | Phase 18 |
| F15 | Subscriptions, email password reset | Later |

**Business rules**

- Orders are accepted only if the restaurant is active, accepting orders and open, and the QR code and table are active.
- Menu prices exclude tax. Tax is one percentage per restaurant, default 0.
- A menu item stays in old orders and reports after deletion.
- Sales reports count `COMPLETED` orders only, grouped by the restaurant's own timezone.
- Restaurants are active immediately after registration; the super admin can deactivate them.

## 3. Non-functional requirements

| Quality | Target |
|---|---|
| Performance | Public menu API p95 under 300 ms for 200 items; admin APIs under 500 ms |
| Security | Tenant isolation covered by automated tests for every tenant endpoint |
| Correctness | Money is `NUMERIC(10,2)` / `BigDecimal`, never `double` |
| Usability | Customer UI works from 360 px width; dashboard pages are tested from 768 px |
| Scalability | Stateless API; one instance is enough for the MVP |
| Maintainability | Modules grouped by feature; schema changes only through Flyway |
| Observability | Request ID in every log line and error response; health endpoint |

## 4. User roles and permissions

`SUPER_ADMIN` is a platform role. `OWNER` and `STAFF` are roles **within a restaurant**, so one user can own two restaurants or work in several.

| Action | Super admin | Owner | Staff | Customer |
|---|:-:|:-:|:-:|:-:|
| Manage all restaurants and platform users | ✓ | | | |
| Platform statistics | ✓ | | | |
| Edit restaurant, settings, hours | | ✓ | | |
| Manage menu, tables, QR codes, staff | | ✓ | | |
| View reports | | ✓ | | |
| View and progress orders | | ✓ | ✓ | |
| View menu, place and track own order | | | | ✓ |

The super admin does not automatically get access to tenant endpoints. Platform needs are served by separate `/admin` endpoints, which limits the damage from a compromised admin account.

The first super admin is created at startup from environment variables. No public endpoint can create one.

## 5. Complete application workflow

**Owner setup:** register → complete profile and hours → add categories → add items → create tables → generate QR codes → print.

**Customer order:**

```mermaid
sequenceDiagram
    actor C as Customer
    participant R as React app
    participant S as Spring Boot
    participant D as PostgreSQL
    actor K as Staff
    C->>R: Scan QR, open /r/greenleaf/t/TOKEN
    R->>S: GET /public/qr/TOKEN
    S->>D: Find active QR, table, restaurant
    S-->>R: Restaurant and table
    R->>S: GET /public/qr/TOKEN/menu
    S-->>R: Categories and items
    C->>R: Fill cart, place order
    R->>S: POST /public/orders with Idempotency-Key
    S->>D: One transaction: validate, price, save order, items, history
    S-->>R: 201 with order publicId
    loop Every 5 seconds
        K->>S: Dashboard polls for orders
        R->>S: Customer polls GET /public/orders/publicId
    end
    K->>S: PATCH status ACCEPTED
    S->>D: Validate transition, update, add history
    S-->>R: Next poll shows ACCEPTED
```

**Order lifecycle:**

```mermaid
stateDiagram-v2
    [*] --> NEW
    NEW --> ACCEPTED
    NEW --> REJECTED
    NEW --> CANCELLED
    ACCEPTED --> PREPARING
    ACCEPTED --> CANCELLED
    PREPARING --> READY
    PREPARING --> CANCELLED
    READY --> SERVED
    SERVED --> COMPLETED
    COMPLETED --> [*]
    REJECTED --> [*]
    CANCELLED --> [*]
```

A customer can cancel only from `NEW`. Staff can cancel from `NEW`, `ACCEPTED` or `PREPARING`. Rejecting or cancelling by staff needs a reason. Any other transition returns `409`.

**Polling or WebSocket**

| | Polling (MVP) | WebSocket (Phase 18) |
|---|---|---|
| Advantages | Plain HTTP, easy to debug, recovers by itself after network loss | Near-instant, no repeated empty requests |
| Disadvantages | Up to 5 s delay, wasted requests | Connection handling, reconnection, separate authorization, a broker when running several instances |

Polling remains as the fallback after WebSocket is added.

## 6. System architecture

A **modular monolith**: one deployable application, divided internally by feature. It gives simple local development and real database transactions across orders, menu and tables.

```mermaid
flowchart LR
    CP[Customer phone] --> FE[React SPA]
    AD[Owner or staff browser] --> FE
    FE -->|JSON over HTTP| SEC
    subgraph API[Spring Boot]
        SEC[Security filters] --> CT[Controllers]
        CT --> SV[Services]
        SV --> RP[Repositories]
        SV --> QR[ZXing QR generator]
        SV --> ST[StorageService]
    end
    RP -->|JDBC| PG[(PostgreSQL)]
    ST --> FS[(Local disk, object storage later)]
```

How one request travels:

1. Axios sends JSON, with `Authorization: Bearer ...` for protected endpoints.
2. The security filter chain validates the JWT and stores the user in the `SecurityContext`.
3. `DispatcherServlet` selects the controller; Jackson converts JSON to a DTO; Bean Validation checks it.
4. The service applies business rules inside a transaction.
5. The repository uses Hibernate, which sends parameterized SQL over a pooled JDBC connection.
6. The service maps entities to a response DTO, returned as JSON.
7. Any exception goes to `@RestControllerAdvice`, which returns a consistent error body.

**React** owns presentation, cart state and input hints. **Spring Boot** owns every rule, price and permission. **PostgreSQL** is the last line of defence through constraints.

## 7. Database ER diagram

```mermaid
erDiagram
    ROLES ||--o{ USERS : "platform role"
    ROLES ||--o{ RESTAURANT_USERS : "restaurant role"
    USERS ||--o{ RESTAURANT_USERS : "belongs to"
    RESTAURANTS ||--o{ RESTAURANT_USERS : "has members"
    USERS ||--o{ REFRESH_TOKENS : "has"
    RESTAURANTS ||--|| RESTAURANT_SETTINGS : "configured by"
    RESTAURANTS ||--o{ RESTAURANT_WORKING_HOURS : "opens"
    RESTAURANTS ||--o{ CATEGORIES : "has"
    CATEGORIES ||--o{ MENU_ITEMS : "groups"
    RESTAURANTS ||--o{ RESTAURANT_TABLES : "has"
    RESTAURANT_TABLES ||--o{ QR_CODES : "identified by"
    RESTAURANT_TABLES ||--o{ ORDERS : "receives"
    RESTAURANTS ||--o{ ORDERS : "receives"
    RESTAURANTS ||--o{ ORDER_COUNTERS : "numbers orders"
    ORDERS ||--|{ ORDER_ITEMS : "contains"
    MENU_ITEMS ||--o{ ORDER_ITEMS : "referenced by"
    ORDERS ||--|{ ORDER_STATUS_HISTORY : "records"
    ORDERS ||--o{ PAYMENTS : "paid by"

    USERS {
        bigint id PK
        varchar email UK
        varchar password_hash
        bigint platform_role_id FK
        boolean active
    }
    RESTAURANTS {
        bigint id PK
        varchar slug UK
        varchar name
        varchar status
    }
    RESTAURANT_USERS {
        bigint id PK
        bigint restaurant_id FK
        bigint user_id FK
        bigint role_id FK
        boolean active
    }
    RESTAURANT_SETTINGS {
        bigint restaurant_id PK, FK
        numeric tax_percent
        varchar timezone
    }
    CATEGORIES {
        bigint id PK
        bigint restaurant_id FK
        varchar name
    }
    MENU_ITEMS {
        bigint id PK
        bigint restaurant_id FK
        bigint category_id FK
        numeric price
        varchar food_type
        boolean available
    }
    RESTAURANT_TABLES {
        bigint id PK
        bigint restaurant_id FK
        varchar table_number
    }
    QR_CODES {
        bigint id PK
        bigint restaurant_id FK
        bigint table_id FK
        varchar token UK
        varchar status
    }
    ORDERS {
        bigint id PK
        uuid public_id UK
        bigint restaurant_id FK
        bigint table_id FK
        uuid idempotency_key
        varchar status
        numeric total_amount
    }
    ORDER_ITEMS {
        bigint id PK
        bigint order_id FK
        bigint menu_item_id FK
        varchar item_name
        numeric unit_price
        int quantity
    }
    ORDER_STATUS_HISTORY {
        bigint id PK
        bigint order_id FK
        varchar from_status
        varchar to_status
    }
    PAYMENTS {
        bigint id PK
        bigint order_id FK
        numeric amount
        varchar status
    }
```

## 8. Complete database schema

Shown as PostgreSQL DDL because that states types, keys, defaults and constraints precisely. It is the basis for the Flyway migrations in Phase 5.

Two tables are added to the original list: `refresh_tokens` (secure logout) and `order_counters` (short daily order numbers without collisions).

```sql
CREATE TABLE roles (
    id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code  VARCHAR(30) NOT NULL UNIQUE,
    scope VARCHAR(20) NOT NULL CHECK (scope IN ('PLATFORM', 'RESTAURANT'))
);
INSERT INTO roles (code, scope) VALUES
    ('SUPER_ADMIN', 'PLATFORM'), ('OWNER', 'RESTAURANT'), ('STAFF', 'RESTAURANT');

CREATE TABLE users (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    full_name            VARCHAR(120) NOT NULL,
    email                VARCHAR(255) NOT NULL,
    phone                VARCHAR(20),
    password_hash        VARCHAR(100) NOT NULL,
    platform_role_id     BIGINT REFERENCES roles (id),   -- NULL for ordinary users
    must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
    active               BOOLEAN NOT NULL DEFAULT TRUE,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_users_email ON users (lower(email));

CREATE TABLE refresh_tokens (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash  VARCHAR(64) NOT NULL UNIQUE,                -- SHA-256; raw token is never stored
    family_id   UUID NOT NULL,                           -- one login session
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_refresh_tokens_user ON refresh_tokens (user_id);
CREATE INDEX ix_refresh_tokens_family ON refresh_tokens (family_id);

CREATE TABLE restaurants (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name          VARCHAR(150) NOT NULL,
    slug          VARCHAR(80) NOT NULL UNIQUE,
    description   VARCHAR(1000),
    phone         VARCHAR(20),
    email         VARCHAR(255),
    address_line  VARCHAR(255),
    city          VARCHAR(100),
    state         VARCHAR(100),
    postal_code   VARCHAR(12),
    logo_path     VARCHAR(255),
    cover_path    VARCHAR(255),
    status        VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE restaurant_users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    restaurant_id BIGINT NOT NULL REFERENCES restaurants (id),
    user_id       BIGINT NOT NULL REFERENCES users (id),
    role_id       BIGINT NOT NULL REFERENCES roles (id),
    active        BOOLEAN NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (restaurant_id, user_id)
);
CREATE INDEX ix_restaurant_users_user ON restaurant_users (user_id);

CREATE TABLE restaurant_settings (
    restaurant_id    BIGINT PRIMARY KEY REFERENCES restaurants (id),
    currency         VARCHAR(3) NOT NULL DEFAULT 'INR',
    timezone         VARCHAR(50) NOT NULL DEFAULT 'Asia/Kolkata',
    tax_percent      NUMERIC(5,2) NOT NULL DEFAULT 0 CHECK (tax_percent BETWEEN 0 AND 100),
    accepting_orders BOOLEAN NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Several rows per day allow lunch and dinner. closes_at < opens_at means past midnight.
CREATE TABLE restaurant_working_hours (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    restaurant_id BIGINT NOT NULL REFERENCES restaurants (id),
    day_of_week   SMALLINT NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),  -- 1 = Monday
    opens_at      TIME NOT NULL,
    closes_at     TIME NOT NULL,
    CHECK (opens_at <> closes_at),
    UNIQUE (restaurant_id, day_of_week, opens_at)
);

CREATE TABLE categories (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    restaurant_id BIGINT NOT NULL REFERENCES restaurants (id),
    name          VARCHAR(100) NOT NULL,
    description   VARCHAR(500),
    display_order INTEGER NOT NULL DEFAULT 0,
    active        BOOLEAN NOT NULL DEFAULT TRUE,
    deleted_at    TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (restaurant_id, id)                           -- target for composite foreign keys
);
CREATE UNIQUE INDEX uq_categories_name
    ON categories (restaurant_id, lower(name)) WHERE deleted_at IS NULL;

CREATE TABLE menu_items (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    restaurant_id BIGINT NOT NULL REFERENCES restaurants (id),
    category_id   BIGINT NOT NULL,
    name          VARCHAR(150) NOT NULL,
    description   VARCHAR(1000),
    price         NUMERIC(10,2) NOT NULL CHECK (price >= 0),
    food_type     VARCHAR(10) NOT NULL CHECK (food_type IN ('VEG', 'NON_VEG', 'EGG')),
    image_path    VARCHAR(255),
    available     BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INTEGER NOT NULL DEFAULT 0,
    deleted_at    TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (restaurant_id, id),
    FOREIGN KEY (restaurant_id, category_id) REFERENCES categories (restaurant_id, id)
);
CREATE INDEX ix_menu_items_category
    ON menu_items (restaurant_id, category_id, display_order) WHERE deleted_at IS NULL;

CREATE TABLE restaurant_tables (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    restaurant_id BIGINT NOT NULL REFERENCES restaurants (id),
    table_number  VARCHAR(20) NOT NULL,
    capacity      SMALLINT CHECK (capacity > 0),
    active        BOOLEAN NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (restaurant_id, id)
);
CREATE UNIQUE INDEX uq_tables_number ON restaurant_tables (restaurant_id, lower(table_number));

CREATE TABLE qr_codes (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    restaurant_id  BIGINT NOT NULL REFERENCES restaurants (id),
    table_id       BIGINT NOT NULL,
    token          VARCHAR(32) NOT NULL UNIQUE,
    status         VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                   CHECK (status IN ('ACTIVE', 'INACTIVE', 'REPLACED')),
    expires_at     TIMESTAMPTZ,                          -- NULL: does not expire
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    FOREIGN KEY (restaurant_id, table_id) REFERENCES restaurant_tables (restaurant_id, id)
);
-- A table has at most one current code; replaced codes remain as history.
CREATE UNIQUE INDEX uq_qr_current_per_table ON qr_codes (table_id) WHERE status <> 'REPLACED';
CREATE INDEX ix_qr_codes_restaurant ON qr_codes (restaurant_id, table_id);

CREATE TABLE order_counters (
    restaurant_id BIGINT NOT NULL REFERENCES restaurants (id),
    business_date DATE NOT NULL,
    last_number   INTEGER NOT NULL,
    PRIMARY KEY (restaurant_id, business_date)
);

CREATE TABLE orders (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id            UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    restaurant_id        BIGINT NOT NULL REFERENCES restaurants (id),
    table_id             BIGINT NOT NULL,
    business_date        DATE NOT NULL,                  -- date in the restaurant's timezone
    order_number         INTEGER NOT NULL,
    idempotency_key      UUID NOT NULL,
    status               VARCHAR(20) NOT NULL DEFAULT 'NEW' CHECK (status IN
        ('NEW','ACCEPTED','PREPARING','READY','SERVED','COMPLETED','REJECTED','CANCELLED')),
    customer_name        VARCHAR(100),
    customer_phone       VARCHAR(20),
    special_instructions VARCHAR(500),
    currency             VARCHAR(3) NOT NULL,
    subtotal             NUMERIC(10,2) NOT NULL CHECK (subtotal >= 0),
    tax_percent          NUMERIC(5,2) NOT NULL CHECK (tax_percent >= 0),
    tax_amount           NUMERIC(10,2) NOT NULL CHECK (tax_amount >= 0),
    total_amount         NUMERIC(10,2) NOT NULL,
    version              BIGINT NOT NULL DEFAULT 0,      -- optimistic locking
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (total_amount = subtotal + tax_amount),
    UNIQUE (restaurant_id, id),
    UNIQUE (restaurant_id, idempotency_key),
    UNIQUE (restaurant_id, business_date, order_number),
    FOREIGN KEY (restaurant_id, table_id) REFERENCES restaurant_tables (restaurant_id, id)
);
CREATE INDEX ix_orders_status ON orders (restaurant_id, status, created_at DESC);
CREATE INDEX ix_orders_created ON orders (restaurant_id, created_at DESC);

CREATE TABLE order_items (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    restaurant_id        BIGINT NOT NULL,
    order_id             BIGINT NOT NULL,
    menu_item_id         BIGINT NOT NULL,
    item_name            VARCHAR(150) NOT NULL,          -- snapshot
    category_name        VARCHAR(100) NOT NULL,          -- snapshot
    unit_price           NUMERIC(10,2) NOT NULL CHECK (unit_price >= 0),  -- snapshot
    quantity             INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 50),
    line_total           NUMERIC(10,2) NOT NULL,
    special_instructions VARCHAR(300),
    CHECK (line_total = unit_price * quantity),
    FOREIGN KEY (restaurant_id, order_id) REFERENCES orders (restaurant_id, id),
    FOREIGN KEY (restaurant_id, menu_item_id) REFERENCES menu_items (restaurant_id, id)
);
CREATE INDEX ix_order_items_order ON order_items (restaurant_id, order_id);
CREATE INDEX ix_order_items_menu_item ON order_items (restaurant_id, menu_item_id);

CREATE TABLE order_status_history (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id           BIGINT NOT NULL REFERENCES orders (id),
    from_status        VARCHAR(20),                      -- NULL for the first row
    to_status          VARCHAR(20) NOT NULL,
    changed_by_user_id BIGINT REFERENCES users (id),     -- NULL: customer
    reason             VARCHAR(300),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_order_history_order ON order_status_history (order_id, created_at);

-- Designed now; its migration is added only when payments are built (Phase 18).
CREATE TABLE payments (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    restaurant_id       BIGINT NOT NULL,
    order_id            BIGINT NOT NULL,
    method              VARCHAR(20) NOT NULL CHECK (method IN ('CASH', 'UPI', 'ONLINE')),
    status              VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                        CHECK (status IN ('PENDING', 'PAID', 'FAILED', 'REFUNDED')),
    amount              NUMERIC(10,2) NOT NULL CHECK (amount >= 0),
    provider            VARCHAR(30),
    provider_order_id   VARCHAR(100),
    provider_payment_id VARCHAR(100),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (provider, provider_payment_id),
    FOREIGN KEY (restaurant_id, order_id) REFERENCES orders (restaurant_id, id)
);
CREATE INDEX ix_payments_order ON payments (restaurant_id, order_id);
```

### Concepts used

- **One-to-one:** a restaurant and its settings. The settings primary key is also the foreign key, so a second row is impossible.
- **One-to-many:** a restaurant and its tables; an order and its items.
- **Many-to-many:** users and restaurants, through `restaurant_users`, which also carries the role.
- **Normalization:** each fact is stored once (third normal form), with deliberate exceptions. Order items copy the name and price because they record what was sold at that moment. `restaurant_id` is repeated in child tables to enforce isolation.
- **Referential integrity:** composite foreign keys such as `(restaurant_id, category_id)` make it impossible for restaurant A's item to point to restaurant B's category, even if application code has a bug.
- **Indexes:** chosen for real queries, for example `(restaurant_id, status, created_at)` for the live order screen. Each index slows writes slightly, so none are added without a query that needs it.
- **Partial indexes:** a deleted category's name can be reused because the unique index covers only live rows.
- **Transactions:** the order, its items, counter and first history row are saved together or not at all.
- **Time:** `TIMESTAMPTZ` stores an instant; the restaurant's timezone is applied for display and reports.

## 9. Backend package structure

Grouped by feature first, then by layer.

```text
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/restaurantqr/
    │   │   ├── RestaurantQrApplication.java
    │   │   ├── config/          CORS, OpenAPI, typed properties
    │   │   ├── security/        SecurityConfig, JwtService, JwtUserConverter,
    │   │   │                    CurrentUser, RestaurantAccessService, RateLimitFilter
    │   │   ├── common/          BaseEntity, PageResponse
    │   │   │   ├── exception/   GlobalExceptionHandler, ApiError, custom exceptions
    │   │   │   └── storage/     StorageService, LocalStorageService
    │   │   ├── auth/            controller, service, repository, entity, dto
    │   │   ├── user/
    │   │   ├── restaurant/      profile, settings, working hours
    │   │   ├── staff/
    │   │   ├── menu/            categories and menu items
    │   │   ├── table/
    │   │   ├── qr/              QrCodeService, QrTokenGenerator, QrImageGenerator
    │   │   ├── publicmenu/      unauthenticated menu API
    │   │   ├── order/           OrderService, OrderPricingService, OrderStatus
    │   │   ├── report/
    │   │   └── platform/        super admin API
    │   └── resources/
    │       ├── application.yml, application-dev.yml, application-prod.yml
    │       └── db/migration/    V1__..., V2__...
    └── test/java/com/restaurantqr/
```

| Layer | Does | Must not |
|---|---|---|
| Controller | HTTP mapping, validation trigger, status codes | Contain business rules |
| Service | Rules, transactions, DTO mapping | Know about HTTP |
| Repository | Queries, always scoped by restaurant | Contain rules |
| Entity | Persistence mapping | Leave the service layer |
| DTO | API contract (Java records) | Contain persistence annotations |

Interfaces are written only where a second implementation is expected, such as `StorageService`. Lombok is limited to `@Getter`, `@Setter`, `@RequiredArgsConstructor` and `@Slf4j`; `@Data` on entities causes `equals`/`hashCode` and lazy-loading problems.

## 10. Frontend folder structure

```text
frontend/
├── package.json, vite.config.js, .env.example
├── src/
│   ├── main.jsx, App.jsx, index.css
│   ├── routes/        AppRoutes, ProtectedRoute, RoleRoute
│   ├── api/           axiosClient, authApi, menuApi, tableApi, qrApi, orderApi, publicApi ...
│   ├── context/       AuthContext, RestaurantContext, CartContext, ToastContext
│   ├── hooks/         useAuth, useCart, useFetch, usePolling, useDebounce
│   ├── components/    ui (Button, Input, Modal, Spinner, EmptyState), layout
│   ├── features/
│   │   ├── auth/      LoginPage, RegisterPage
│   │   ├── admin/     dashboard, profile, settings, categories, items, tables, qr,
│   │   │              orders, staff, reports
│   │   ├── platform/  super admin pages
│   │   └── customer/  MenuPage, ItemDetails, CartPage, CheckoutPage,
│   │                  ConfirmationPage, TrackOrderPage
│   └── utils/         money, dates, validators
└── tests/e2e/         Playwright
```

| Route | Page | Access |
|---|---|---|
| `/login`, `/register` | Authentication | Public |
| `/admin` | Overview | Owner, staff |
| `/admin/orders` | Orders | Owner, staff |
| `/admin/profile`, `/settings`, `/categories`, `/items`, `/tables`, `/qr`, `/staff`, `/reports` (all under `/admin`) | Management | Owner |
| `/platform/*` | Restaurants, users, statistics | Super admin |
| `/r/:slug/t/:token` | Customer menu | Public |
| `/r/:slug/t/:token/cart`, `/checkout` | Cart, checkout | Public |
| `/orders/:publicId` | Confirmation and tracking | Public |

- The access token is held in memory. The cart is stored in `localStorage` per QR token, so refreshing keeps it and two restaurants never mix.
- Admin and customer pages are lazy-loaded separately, so diners do not download dashboard code.
- The open dish is kept in the address (`?item=21`), so the phone's Back button closes it instead of leaving the menu.
- Every page that loads data shows a message and **Try again** when loading fails. A failed refresh keeps the content that is already shown.
- The overview lists what still stops customers from ordering, such as missing opening hours, and shows today's figures, open orders and popular dishes.
- The look is white panels floating on a warm grey, orange for actions, and food photos on near-black. Colours, the typeface (Rubik) and the three patterns (`panel`, `dark-food`, `ticket`) are defined once in `src/index.css`. Text on orange is white only from `brand-600` on, because lighter orange is hard to read.
- The management menu is a sidebar from 1024 px. On smaller screens it opens with a Menu button.
- `RoleRoute` only improves navigation. Real access control is in the backend.

## 11. REST API specification

**Conventions**

- Base path `/api/v1`. JSON in and out. Times are ISO-8601 UTC. Money is a JSON number with two decimals.
- `{rid}` is the restaurant ID. The backend checks membership on every request containing it.
- Lists that grow use `?page=0&size=20` (maximum 100) and return `{"content":[],"page":0,"size":20,"totalElements":0,"totalPages":0}`.
- `PUT` replaces editable fields; `PATCH` changes one aspect.

**Common errors**

| Status | Meaning |
|---|---|
| 400 | Validation failed or malformed JSON |
| 401 | Missing, invalid or expired access token |
| 403 | Member of the restaurant, but the role is insufficient |
| 404 | Not found, **or the user is not a member of that restaurant** |
| 409 | Conflict with current state |
| 413 / 415 | File too large / wrong file type |
| 429 | Rate limit exceeded |

```json
{
  "timestamp": "2026-12-25T10:15:30Z",
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "path": "/api/v1/restaurants/1/categories",
  "requestId": "b7c1e0",
  "fieldErrors": [{ "field": "name", "message": "must not be blank" }]
}
```

Only the endpoint-specific errors are listed below.

### 11.1 Authentication

| Method and URL | Purpose | Access | Success | Specific errors |
|---|---|---|---|---|
| `POST /auth/register` | Create owner and first restaurant | Public | 201 `AuthResponse` | 409 email in use |
| `POST /auth/login` | Log in | Public | 200 `AuthResponse` | 401 bad credentials |
| `POST /auth/refresh` | Rotate refresh token (cookie, no body) | Refresh cookie | 200 `AuthResponse` | 401 |
| `POST /auth/logout` | Revoke session (no body) | Refresh cookie | 204 | |
| `GET /auth/me` | Current user and memberships | Logged in | 200 `UserSummary` | |
| `POST /auth/change-password` | Change password, revoke all sessions | Logged in | 204 | 400 wrong current password |

```jsonc
// POST /auth/register
{ "fullName": "Asha Rao", "email": "asha@example.com", "password": "a-long-password",
  "restaurantName": "Green Leaf" }
// POST /auth/login
{ "email": "asha@example.com", "password": "a-long-password" }
// POST /auth/change-password
{ "currentPassword": "a-long-password", "newPassword": "another-long-password" }
// AuthResponse (the refresh token is set as an HttpOnly cookie, not returned here)
{ "accessToken": "eyJ...", "expiresInSeconds": 900, "user": { /* UserSummary */ } }
// UserSummary
{ "id": 1, "fullName": "Asha Rao", "email": "asha@example.com", "platformRole": null,
  "mustChangePassword": false,
  "memberships": [{ "restaurantId": 1, "restaurantName": "Green Leaf", "slug": "greenleaf", "role": "OWNER" }] }
```

Validation: name 2–120; valid email up to 255; password at least 10 characters and at most 72 bytes (BCrypt's limit); restaurant name 2–150.

### 11.2 Restaurants

| Method and URL | Purpose | Access | Success |
|---|---|---|---|
| `POST /restaurants` | Add another restaurant; caller becomes owner | Logged in | 201 `Restaurant` |
| `GET /restaurants` | Restaurants the caller belongs to | Logged in | 200 `Restaurant[]` |
| `GET /restaurants/{rid}` | Profile | Owner, staff | 200 `Restaurant` |
| `PUT /restaurants/{rid}` | Update profile | Owner | 200 `Restaurant` |
| `PUT /restaurants/{rid}/logo`, `/cover` | Upload image, multipart field `file` | Owner | 200 `Restaurant` |
| `GET /restaurants/{rid}/settings` | Settings | Owner, staff | 200 `Settings` |
| `PUT /restaurants/{rid}/settings` | Update settings | Owner | 200 `Settings` |
| `GET /restaurants/{rid}/working-hours` | Opening hours | Owner, staff | 200 `Hours` |
| `PUT /restaurants/{rid}/working-hours` | Replace the whole week | Owner | 200 `Hours` |

```jsonc
// POST and PUT request
{ "name": "Green Leaf", "description": "South Indian", "phone": "+919800000000",
  "email": "hello@example.com", "addressLine": "12 MG Road", "city": "Bengaluru",
  "state": "Karnataka", "postalCode": "560001" }
// Restaurant: the same fields, plus
{ "id": 1, "slug": "greenleaf", "logoUrl": "/files/ab12.jpg", "coverUrl": null, "status": "ACTIVE" }
// Settings, request and response
{ "currency": "INR", "timezone": "Asia/Kolkata", "taxPercent": 5.00, "acceptingOrders": true }
// Hours, request and response
{ "hours": [{ "dayOfWeek": 1, "opensAt": "11:00", "closesAt": "23:00" }] }
```

Validation: tax 0–100; a real IANA timezone; day 1–7; hours must not overlap. Images: JPEG or PNG, up to 5 MB and 25 megapixels; stored at most 1600 px wide or high.

### 11.3 Staff

| Method and URL | Purpose | Access | Success | Specific errors |
|---|---|---|---|---|
| `GET /restaurants/{rid}/staff` | List | Owner | 200 `Staff[]` | |
| `POST /restaurants/{rid}/staff` | Create account with temporary password | Owner | 201 `Staff` | 409 email in use |
| `PATCH /restaurants/{rid}/staff/{staffId}` | Activate or deactivate | Owner | 200 `Staff` | 409 target is an owner |
| `POST /restaurants/{rid}/staff/{staffId}/reset-password` | Set a new temporary password | Owner | 204 | 409 user belongs to another restaurant too |

```jsonc
// POST
{ "fullName": "Ravi K", "email": "ravi@example.com", "temporaryPassword": "temporary-pass" }
// PATCH
{ "active": false }
// reset-password
{ "temporaryPassword": "temporary-pass-2" }
// Staff
{ "id": 7, "userId": 12, "fullName": "Ravi K", "email": "ravi@example.com", "role": "STAFF", "active": true }
```

The list includes owners, marked by `role`. Temporary passwords must be changed at first login; until then every endpoint except `/auth/me` and `/auth/change-password` returns 403. In the MVP an existing account cannot be attached to a second restaurant as staff; that needs an invitation the user accepts.

### 11.4 Categories

| Method and URL | Purpose | Access | Success | Specific errors |
|---|---|---|---|---|
| `GET /restaurants/{rid}/categories` | List in display order | Owner, staff | 200 `Category[]` | |
| `POST /restaurants/{rid}/categories` | Create | Owner | 201 `Category` | 409 duplicate name |
| `PUT /restaurants/{rid}/categories/{id}` | Update | Owner | 200 `Category` | 409 duplicate name |
| `DELETE /restaurants/{rid}/categories/{id}` | Soft delete | Owner | 204 | 409 still contains items |

```jsonc
// Request
{ "name": "Starters", "description": "Small plates", "displayOrder": 1, "active": true }
// Category
{ "id": 3, "name": "Starters", "description": "Small plates", "displayOrder": 1, "active": true, "itemCount": 8 }
```

Validation: name 1–100, description up to 500, display order 0 or more.

### 11.5 Menu items

| Method and URL | Purpose | Access | Success |
|---|---|---|---|
| `GET /restaurants/{rid}/menu-items?categoryId=&search=&page=` | List | Owner, staff | 200 page of `MenuItem` |
| `GET /restaurants/{rid}/menu-items/{id}` | One item | Owner, staff | 200 `MenuItem` |
| `POST /restaurants/{rid}/menu-items` | Create | Owner | 201 `MenuItem` |
| `PUT /restaurants/{rid}/menu-items/{id}` | Update | Owner | 200 `MenuItem` |
| `PATCH /restaurants/{rid}/menu-items/{id}/availability` | Mark in or out of stock | Owner | 200 `MenuItem` |
| `PUT /restaurants/{rid}/menu-items/{id}/image` | Upload image, multipart field `file` | Owner | 200 `MenuItem` |
| `DELETE /restaurants/{rid}/menu-items/{id}` | Soft delete | Owner | 204 |

```jsonc
// POST and PUT request
{ "categoryId": 3, "name": "Paneer Tikka", "description": "Char-grilled", "price": 240.00,
  "foodType": "VEG", "available": true, "displayOrder": 1 }
// PATCH availability
{ "available": false }
// MenuItem
{ "id": 21, "categoryId": 3, "categoryName": "Starters", "name": "Paneer Tikka",
  "description": "Char-grilled", "price": 240.00, "foodType": "VEG",
  "imageUrl": "/files/cd34.jpg", "available": true, "displayOrder": 1 }
```

Validation: name 1–150; price 0–99,999.99 with at most two decimals; food type `VEG`, `NON_VEG` or `EGG`; the category must belong to `{rid}`, otherwise 404.

### 11.6 Tables

| Method and URL | Purpose | Access | Success | Specific errors |
|---|---|---|---|---|
| `GET /restaurants/{rid}/tables` | List with QR status | Owner, staff | 200 `Table[]` | |
| `POST /restaurants/{rid}/tables` | Create | Owner | 201 `Table` | 409 duplicate number |
| `PUT /restaurants/{rid}/tables/{id}` | Update or deactivate | Owner | 200 `Table` | 409 duplicate number |
| `DELETE /restaurants/{rid}/tables/{id}` | Delete an unused table and its QR codes | Owner | 204 | 409 has orders; deactivate instead |

```jsonc
// Request
{ "tableNumber": "T1", "capacity": 4, "active": true }
// Table
{ "id": 5, "tableNumber": "T1", "capacity": 4, "active": true, "qrCodeId": 9, "qrStatus": "ACTIVE" }
```

Validation: number 1–20 characters; capacity empty or 1–100.

### 11.7 QR codes

| Method and URL | Purpose | Access | Success | Specific errors |
|---|---|---|---|---|
| `GET /restaurants/{rid}/qr-codes` | List current codes | Owner | 200 `QrCode[]` | |
| `POST /restaurants/{rid}/qr-codes` | Generate for one or many tables | Owner | 201 `QrCode[]` | 409 a table already has one |
| `POST /restaurants/{rid}/qr-codes/{id}/regenerate` | Replace; the old code stops working | Owner | 201 `QrCode` | 409 already replaced |
| `PATCH /restaurants/{rid}/qr-codes/{id}` | Activate or deactivate | Owner | 200 `QrCode` | 409 already replaced |
| `GET /restaurants/{rid}/qr-codes/{id}/image?format=png&size=512` | Download `image/png` or `image/svg+xml` | Owner | 200 file | |

```jsonc
// POST generate
{ "tableIds": [5, 6, 7], "expiresAt": null }
// PATCH
{ "status": "INACTIVE" }
// QrCode
{ "id": 9, "tableId": 5, "tableNumber": "T1", "token": "Jx3v0cQ1T7mZk9aLw2RtYg",
  "url": "https://ourapp.com/r/greenleaf/t/Jx3v0cQ1T7mZk9aLw2RtYg",
  "status": "ACTIVE", "expiresAt": null, "createdAt": "2026-12-25T10:00:00Z" }
```

Validation: 1–100 distinct table IDs, all in `{rid}`; bulk generation is all or nothing; expiry in the future; size 128–2048. Printing uses a React print page.

### 11.8 Public customer API

No login. Placing orders is rate limited. Never returns internal data such as staff or sales.

| Method and URL | Purpose | Success | Specific errors |
|---|---|---|---|
| `GET /public/qr/{token}` | Resolve restaurant and table | 200 `PublicContext` | 404 unknown token; 410 inactive, replaced or expired |
| `GET /public/qr/{token}/menu` | Active categories and items | 200 `PublicMenu` | 404, 410 |
| `POST /public/orders` | Place order; `Idempotency-Key: <UUID>` header required | 201 `PublicOrder`; 200 if the key was already used | 404, 410; 409 see below |
| `GET /public/orders/{publicId}` | Track | 200 `PublicOrder` | 404 |
| `POST /public/orders/{publicId}/cancel` | Cancel while `NEW` (no body) | 200 `PublicOrder` | 409 already accepted |

```jsonc
// PublicContext
{ "restaurant": { "name": "Green Leaf", "slug": "greenleaf", "description": "South Indian",
    "logoUrl": "/files/ab12.jpg", "coverUrl": null, "currency": "INR", "taxPercent": 5.00 },
  "table": { "tableNumber": "T1" }, "canOrder": true, "unavailableReason": null }
// PublicMenu
{ "categories": [{ "id": 3, "name": "Starters", "items": [
    { "id": 21, "name": "Paneer Tikka", "description": "Char-grilled", "price": 240.00,
      "foodType": "VEG", "imageUrl": "/files/cd34.jpg", "available": true }] }] }
// POST /public/orders
{ "qrToken": "Jx3v0cQ1T7mZk9aLw2RtYg", "customerName": "Meera", "customerPhone": null,
  "specialInstructions": "Less spicy", "expectedTotal": 504.00,
  "items": [{ "menuItemId": 21, "quantity": 2, "specialInstructions": null }] }
// PublicOrder
{ "publicId": "7f0c6f0e-3a51-4f0e-9a57-0d8f5a0b9c11", "orderNumber": 42, "tableNumber": "T1",
  "restaurantName": "Green Leaf", "status": "NEW", "currency": "INR",
  "subtotal": 480.00, "taxPercent": 5.00, "taxAmount": 24.00, "totalAmount": 504.00,
  "items": [{ "name": "Paneer Tikka", "unitPrice": 240.00, "quantity": 2, "lineTotal": 480.00 }],
  "history": [{ "status": "NEW", "reason": null, "at": "2026-12-25T10:20:00Z" }] }
```

- `unavailableReason` is `null`, `RESTAURANT_INACTIVE`, `TABLE_INACTIVE`, `NOT_ACCEPTING_ORDERS` or `CLOSED`. The menu stays readable in all of these cases.
- `expectedTotal` is never used as the price. The backend calculates the total itself and returns `409 PRICE_CHANGED` if they differ, so a customer is not charged an amount they did not see.
- Other 409 codes: `ITEM_UNAVAILABLE`, `RESTAURANT_CLOSED`, `NOT_ACCEPTING_ORDERS`. After a 409 the browser reloads the menu, which shows what changed.
- Tax is calculated once on the subtotal and rounded half up to two decimals. `cart.js` repeats the calculation only for display.
- Limits: 60 order requests per minute per IP address (restaurant Wi-Fi shares one address) and 20 orders per table in 10 minutes. Both return 429.
- `PublicOrder` also contains the order note and item notes, but never the customer's name or phone number.
- Validation: 1–50 lines, quantity 1–50, name up to 100, order note up to 500, item note up to 300.
- Search and food type filters run in the browser because the full menu is already loaded. Categories without items are left out; sold-out items stay, with `available: false`.

### 11.9 Orders (restaurant)

| Method and URL | Purpose | Access | Success | Specific errors |
|---|---|---|---|---|
| `GET /restaurants/{rid}/orders?status=&from=&to=&page=` | Live list and history, newest first; `status` can be repeated | Owner, staff | 200 page of `Order` | |
| `GET /restaurants/{rid}/orders/{id}` | Details with history | Owner, staff | 200 `{"order": Order, "history": [...]}` | |
| `PATCH /restaurants/{rid}/orders/{id}/status` | Change status | Owner, staff | 200 `Order` | 409 invalid transition or changed by someone else |

```jsonc
// PATCH
{ "status": "ACCEPTED", "reason": null, "version": 0 }
// Order: the PublicOrder fields except publicId, restaurantName and history, plus
{ "id": 100, "version": 1, "customerName": "Meera", "customerPhone": null,
  "specialInstructions": "Less spicy", "createdAt": "2026-12-25T10:20:00Z",
  "businessDate": "2026-12-25" }
// history, only in the details because the list is loaded every few seconds; changedBy is null for the customer
[{ "from": "NEW", "to": "ACCEPTED", "changedBy": "Ravi K", "reason": null, "at": "2026-12-25T10:21:00Z" }]
```

Validation: `reason` is required for `REJECTED` and `CANCELLED`, up to 300 characters. `version` is the value the client last saw. Conflict codes: `ORDER_CHANGED`, `CHANGED_BY_SOMEONE_ELSE`, `INVALID_STATUS_CHANGE`. The customer sees the reason but never the staff member's name.

### 11.10 Reports

Owner only. `from` and `to` are dates in the restaurant's timezone, at most 366 days apart.

| Method and URL | Success response |
|---|---|
| `GET /restaurants/{rid}/reports/summary?from=&to=` | `{"orders":120,"completed":110,"cancelled":4,"rejected":6,"sales":52800.00,"averageOrderValue":480.00}` |
| `GET /restaurants/{rid}/reports/daily?from=&to=` | `[{"date":"2026-12-25","orders":42,"sales":18500.00}]` |
| `GET /restaurants/{rid}/reports/monthly?year=2026` | `[{"month":"2026-12","orders":900,"sales":410000.00}]` |
| `GET /restaurants/{rid}/reports/popular-items?from=&to=&limit=10` | `[{"menuItemId":21,"name":"Paneer Tikka","quantity":85,"sales":20400.00}]` |
| `GET /restaurants/{rid}/reports/categories?from=&to=` | `[{"category":"Starters","quantity":160,"sales":31000.00}]` |

All return 200. Item and category sales exclude tax; order sales include it.

### 11.11 Platform (super admin only)

| Method and URL | Request | Success |
|---|---|---|
| `GET /admin/restaurants?search=&status=&page=` | None | 200 page of `{"id":1,"name":"Green Leaf","slug":"greenleaf","status":"ACTIVE","ownerEmail":"asha@example.com","ordersLast30Days":900,"lastOrderAt":"2026-12-25T10:20:00Z"}` |
| `PATCH /admin/restaurants/{id}/status` | `{"status":"INACTIVE"}` | 200, same object |
| `GET /admin/users?search=&page=` | None | 200 page of `{"id":1,"fullName":"Asha Rao","email":"asha@example.com","active":true}` |
| `PATCH /admin/users/{id}/status` | `{"active":false}` | 200, same object; 409 when disabling yourself |
| `GET /admin/statistics` | None | 200 `{"restaurants":25,"activeRestaurants":22,"users":80,"ordersToday":640}` |

### 11.12 Payments (Phase 18, not in the MVP)

| Method and URL | Purpose | Access | Request → response |
|---|---|---|---|
| `POST /restaurants/{rid}/orders/{id}/payments/cash` | Record cash | Owner, staff | None → 201 `{"id":1,"method":"CASH","status":"PAID","amount":504.00}` |
| `POST /public/orders/{publicId}/payments` | Start online payment | Public | `{"method":"UPI"}` → 201 `{"paymentId":2,"provider":"RAZORPAY","providerOrderId":"order_x","amount":504.00}` |
| `POST /payments/webhooks/{provider}` | Provider callback | Signature check | Provider body → 200; 400 bad signature |
| `POST /restaurants/{rid}/payments/{id}/refund` | Refund | Owner | `{"reason":"Order cancelled"}` → 202 `{"id":2,"status":"PAID"}` until confirmed |

Only a verified webhook or a server-to-server check marks an online payment as paid.

## 12. QR code generation workflow

```mermaid
flowchart TD
    A[Owner selects tables] --> B[Check membership and that every table belongs to the restaurant]
    B --> C[SecureRandom creates 16 bytes per table]
    C --> D[Encode as a 22-character base64url token]
    D --> E[(Save in qr_codes)]
    E --> F[Build URL from the configured public address]
    F --> G[ZXing creates the QR matrix on request]
    G --> H[Return PNG or SVG]
```

**Scanning:** camera opens URL → React reads the token from the route → `GET /public/qr/{token}` → backend checks the token, expiry, table and restaurant → React loads the live menu.

Decisions:

- **Token length:** the sample `8f92a71c` has only 32 bits, which is guessable at scale. 128 bits is not.
- **Images are not stored.** They are regenerated from the token, so there are no files to keep in sync.
- **Tokens are stored readable** because owners must reprint the same code. This is acceptable since the token is printed in public anyway.
- **The token decides the restaurant; the slug is only for readability.** A wrong or renamed slug does not break printed codes.
- **Error correction level M** with a four-module quiet zone, printed at 3 cm or larger. SVG is preferred for print.
- **The token is not a credential.** Anyone can photograph it, so it only identifies a table and grants nothing beyond public ordering. Staff accepting each order, together with rate limits, is the control against fake remote orders.

**Testing with a real phone locally:** `localhost` on a phone means the phone itself. Run Vite with `--host`, set `APP_PUBLIC_BASE_URL` to `http://<computer-LAN-IP>:5173`, and use the same Wi-Fi. Vite proxies `/api` to port 8080. Codes made this way are for testing only, because the address is part of the image.

## 13. Authentication architecture

| | Access token | Refresh token |
|---|---|---|
| Form | Signed JWT (HS256) | Random opaque value |
| Lifetime | 15 minutes | 7 days |
| Browser storage | JavaScript memory | `HttpOnly`, `SameSite=Strict` cookie, limited to `/api/v1/auth`; `Secure` in production |
| Server storage | None | SHA-256 hash |

```mermaid
sequenceDiagram
    participant R as React
    participant S as Spring Boot
    participant D as PostgreSQL
    R->>S: POST /auth/login
    S->>D: Load user, verify BCrypt hash
    S->>D: Save refresh token hash
    S-->>R: Access token and HttpOnly cookie
    R->>S: Request with Bearer token
    S-->>R: 401 when expired
    R->>S: POST /auth/refresh with cookie
    S->>D: Revoke old token, save new one
    S-->>R: New access token and cookie
    R->>S: Retry the original request
```

- **Why two tokens:** JWTs are quick to verify but hard to revoke, so they live briefly. The refresh token is revocable in the database.
- **Reuse detection:** if a revoked refresh token is presented, the whole session family is revoked, as it may have been stolen. The React client allows only one refresh at a time so that parallel 401s do not trigger this.
- **Logout** revokes the session family and clears the cookie. An access token already issued can remain valid for up to 15 minutes, but the request filter also loads the user's active flag, so disabled accounts stop immediately.
- **The JWT contains only the user ID.** Restaurant roles are read from the database, so removing a staff member takes effect at once.
- **CSRF:** normal APIs use the `Authorization` header, which browsers do not attach automatically. The two cookie endpoints rely on `SameSite=Strict` and an `Origin` check.
- Login failures give one generic message, whether the email or password is wrong.

## 14. Multi-tenant security architecture

Model: shared database, shared schema, `restaurant_id` on tenant data. This is the cheapest model to operate; the cost is that isolation must be enforced deliberately. Four layers do that:

1. **Membership check.** `RestaurantAccessService` looks up `(userId, restaurantId)` in `restaurant_users`. The `{rid}` in a URL is treated as a request, never as proof.
2. **Role check.** `@PreAuthorize("@restaurantAccess.isOwner(#restaurantId)")` or `isMember(...)`.
3. **Scoped queries.** Repositories use `findByIdAndRestaurantId(id, restaurantId)`. Plain `findById` is not used for tenant data.
4. **Database constraints.** Composite foreign keys reject links across restaurants.

Example attack: owner of restaurant 1 calls `PUT /restaurants/1/menu-items/500`, where item 500 belongs to restaurant 2. Layer 1 passes, since they do own restaurant 1. Layer 3 runs `WHERE id = 500 AND restaurant_id = 1`, finds nothing, and returns 404. Calling `/restaurants/2/...` fails at layer 1, also with 404, so restaurant IDs are not confirmed to outsiders.

Customers have no membership. Their restaurant comes from the QR token on the server, and the order API accepts no restaurant ID.

PostgreSQL Row-Level Security could be a fifth layer later. It is left out for now because it complicates connection pooling and debugging.

**Other controls**

| Risk | Control |
|---|---|
| SQL injection | Parameterized JPA queries; no string-built SQL |
| XSS | React escaping; no `dangerouslySetInnerHTML`; no tokens in `localStorage` |
| Malicious uploads | Size limit, decode as a real image, re-encode, random file name; only two images are decoded at once |
| Oversized requests | At most 1 MB of JSON per request |
| Brute force and spam | Per-IP limits on login, registration, password change and ordering (one IPv6 /64 network counts as one address), plus a per-table order limit; in memory for a single instance |
| Forgotten protection | `EndpointSecurityTest` lists every endpoint and fails if a new one is open or skips the membership check |
| Price tampering | Backend loads prices; the request has no price per item |
| Information leaks | Generic 500 message; stack traces only in logs |
| Secrets | Environment variables; `.env` ignored by Git; startup fails if the JWT secret is missing |
| CORS | Explicit allowed origins, no wildcard |

**Accepted for now**

- After a logout or password change, an access token that was already issued works for up to 15 minutes. Deactivating the account stops it at once.
- Registration reveals whether an email has an account, and addresses are not verified. Both need email sending (Phase 18).
- One account can create any number of restaurants. Limits belong to subscriptions (Phase 18).
- Someone with a photo of a QR code can use up that table's order limit. Replacing the code ends it.
- Customer names and phone numbers are kept without a time limit. Decide how long to keep them before launch.

## 15. Testing strategy

Tests are written within each phase; Phase 15 fills gaps and adds browser tests.

| Level | Tools | Covers |
|---|---|---|
| Unit | JUnit 5, Mockito | Totals and rounding, status transitions, opening hours across midnight, token generation |
| Integration | Spring Boot Test, MockMvc, Testcontainers | Endpoints, security, migrations, constraints |
| Tenant isolation | Same | Every tenant endpoint called by another restaurant's owner; expects 404 |
| Concurrency | Same | Two identical order requests create one order; two staff updates give one success and one 409 |
| Component | Vitest, React Testing Library | Login form, menu, cart, checkout, tracking, API errors |
| End to end | Playwright | Register → menu → table → QR → order → tracking → sale; lost replies, changed prices, access rules, every page at phone or tablet size |
| Manual | Postman, real phone | Exploration, camera scanning, print quality |

QR tests decode the generated image with ZXing and compare the URL. Vitest is the runner React Testing Library needs in a Vite project.

## 16. Deployment architecture (after local development)

```mermaid
flowchart LR
    U[Browser] -->|HTTPS| V[Frontend hosting]
    V -->|/api proxied| B[Spring Boot container]
    B --> P[(Managed PostgreSQL)]
    B --> O[(Object storage for images)]
    G[GitHub Actions] --> V
    G --> B
```

- The frontend host forwards `/api` to the backend, so the browser sees one origin and `SameSite=Strict` cookies work.
- Container disks are usually temporary, so images move to object storage through another `StorageService` implementation.
- The final domain must be chosen **before printing real QR codes**.
- Flyway runs at startup; Hibernate only validates (`ddl-auto=validate`).
- Database backups are enabled, and a restore is tested once before launch.

**Security checklist for deployment**

- HTTPS only, with HSTS. Never use the `dev` profile: it opens the API docs and sends the refresh cookie over plain HTTP.
- Tell Spring which proxy to trust (`server.forward-headers-strategy`). Otherwise all visitors appear to have the proxy's address and share one login limit; trusting any sender would let attackers invent addresses.
- The frontend host sends `Content-Security-Policy` (including `frame-ancestors 'none'`), `X-Content-Type-Options` and `Referrer-Policy`.
- New `JWT_SECRET` and database password, different from development. Remove `SUPER_ADMIN_PASSWORD` after the first start and change that password in the app.
- PostgreSQL is not reachable from the internet.

**Local setup:** PostgreSQL on `localhost:5432` with its own database and user, Spring Boot on `8080`, Vite on `5173`, uploads in a Git-ignored folder.

## 17. Development roadmap

| Phase | Deliverable | Done when |
|---|---|---|
| 1–3 | This blueprint | You approve it |
| 4 | Spring Boot project, error handling, health check | App starts and `/actuator/health` returns UP |
| 5 | Database, Flyway migrations | Tables exist and Hibernate validates |
| 6 | Registration, login, refresh, logout, tenant access checks, super admin | Auth tests pass |
| 7 | Restaurant profile, settings, hours, staff, platform admin APIs | Isolation tests pass |
| 8 | Categories, items, images | CRUD and isolation tests pass |
| 9 | Tables | Duplicate numbers rejected |
| 10 | QR generation, download, print, regenerate | A phone scans a generated code |
| 11 | Customer menu | Menu opens from a scan |
| 12 | Cart, checkout, order creation API | Duplicate submission creates one order |
| 13 | Order dashboard, status changes, tracking, reports | Full lifecycle works |
| 14 | Integration review | All pages use real APIs and handle errors |
| 15 | Remaining tests, Playwright | Complete flow passes automatically |
| 16 | Security review | Findings fixed |
| 17 | Docker, deployment | **Starts only when you are ready to deploy** |
| 18 | WebSocket, payments, subscriptions, email reset | Planned separately |

Two refinements to the original order:

- **React screens are built alongside each backend module from Phase 6**, not held until Phase 14. API mistakes then show up while they are cheap to fix.
- **Order creation moves into Phase 12**, because checkout cannot be finished without it.

Each phase ends with an explanation, run commands, sample requests, tests and interview questions.

## 18. Potential challenges and solutions

| Challenge | Solution |
|---|---|
| Customer taps "Place order" twice or retries on a poor network | React creates one idempotency key per checkout; locking the QR code row makes a repeated request wait and then receive the original; a unique constraint is the last defence |
| Price or stock changes while the cart is open | Revalidated in the transaction; 409 explains what changed and the cart refreshes |
| Two staff update the same order | `version` column; the second gets 409 and reloads |
| Order numbers collide under load | Atomic `INSERT ... ON CONFLICT DO UPDATE ... RETURNING` on `order_counters` |
| Prank orders from a photographed QR | Rate limits, staff acceptance, QR regeneration |
| Restaurant open past midnight | Hours logic checks the previous day's closing time |
| Deleted items break old orders | Soft delete plus snapshots |
| Slow lists from N+1 queries | Fetch joins or projections; SQL logged in development |
| A developer forgets a tenant filter | Scoped repository methods, composite keys, isolation tests |
| Phone cannot open a local QR code | Use the LAN address; check the firewall |
