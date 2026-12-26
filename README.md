# Restaurant QR Ordering Platform

Many restaurants share one application. Each restaurant manages its own menu, tables, QR codes, staff, orders and reports. A customer scans the QR code on a table, sees the menu in the phone's browser, orders without an account, and follows the order until it is served.

**Status:** all features of the first version are built and tested on a local computer. It is not deployed yet.

This file explains how the whole project works. [docs/BLUEPRINT.md](docs/BLUEPRINT.md) has the full design: every table column, every API request and response, and the reasons behind decisions.

## Contents

1. [The idea in one minute](#1-the-idea-in-one-minute)
2. [Who uses it](#2-who-uses-it)
3. [Technology](#3-technology)
4. [Run it on your computer](#4-run-it-on-your-computer)
5. [How the parts work together](#5-how-the-parts-work-together)
6. [Workflow: the owner sets up a restaurant](#6-workflow-the-owner-sets-up-a-restaurant)
7. [Workflow: from scan to order](#7-workflow-from-scan-to-order)
8. [Workflow: the restaurant handles the order](#8-workflow-the-restaurant-handles-the-order)
9. [Workflow: reports](#9-workflow-reports)
10. [Workflow: staff accounts](#10-workflow-staff-accounts)
11. [Workflow: platform administrator](#11-workflow-platform-administrator)
12. [Login and sessions](#12-login-and-sessions)
13. [Keeping restaurants apart](#13-keeping-restaurants-apart)
14. [Other security measures](#14-other-security-measures)
15. [Database](#15-database)
16. [API overview](#16-api-overview)
17. [Project folders](#17-project-folders)
18. [Tests](#18-tests)
19. [Making a change](#19-making-a-change)
20. [Common problems](#20-common-problems)
21. [What is not built yet](#21-what-is-not-built-yet)
22. [Glossary](#22-glossary)

## 1. The idea in one minute

```mermaid
flowchart LR
    A[Owner registers] --> B[Adds menu, tables and opening hours]
    B --> C[Creates and prints QR codes]
    C --> D[Customer scans a code]
    D --> E[Chooses dishes and orders]
    E --> F[Staff accept and prepare]
    F --> G[Served and paid at the restaurant]
    G --> H[Sale appears in the reports]
```

Three things make this harder than drawing a QR image:

1. **Restaurants must be isolated.** Restaurant A must never see or change anything of restaurant B.
2. **Orders must be correct.** The price must be right, and a bad connection must not order twice.
3. **Ordering is public.** Anyone on the internet can call it, so it must resist abuse.

## 2. Who uses it

| Role | Logs in? | Can do |
|---|---|---|
| **Customer** | No | Read the menu, order, track the order, cancel it until it is accepted |
| **Staff** | Yes | See and handle the orders of their restaurant |
| **Owner** | Yes | Everything staff can do, and manage the menu, tables, QR codes, opening hours, staff, settings and reports |
| **Super administrator** | Yes | See all restaurants and users, switch them on or off, and see platform totals |

Owner and staff are roles **inside a restaurant**. One person can own two restaurants, or work in several. The super administrator runs the platform and does not automatically get access to a restaurant's menu, orders or reports.

## 3. Technology

| Part | Tools | Why |
|---|---|---|
| Frontend | React, JavaScript, Vite, Tailwind CSS, React Router, Axios | Pages that react at once, with one codebase for customers and owners |
| Backend | Java 17, Spring Boot, Spring Security, JPA/Hibernate | All rules, prices and permissions live here |
| Database | PostgreSQL, Flyway | Strong rules in the database; Flyway creates and updates the tables |
| Login | JWT, BCrypt | Signed tokens; passwords are stored only as hashes |
| QR codes | ZXing | Calculates the QR pattern |
| Tests | JUnit, Mockito, Testcontainers, Vitest, React Testing Library, Playwright | From single functions to a real browser |

The backend is a **modular monolith**: one application, divided inside by feature. One order touches tables, menu, prices and numbering, and here all of that fits in one database transaction.

## 4. Run it on your computer

### You need

Java 17, Maven 3.6.3 or newer, Node.js 22.22 or newer and PostgreSQL 18. Docker is needed only for tests, and Google Chrome only for the browser tests.

### Step 1: create the database (once)

Open `sudo -u postgres psql` and run this. Skip the first line if the database already exists.

```sql
CREATE DATABASE qrgenerator;
CREATE ROLE restaurantqr LOGIN;
\password restaurantqr
ALTER DATABASE qrgenerator OWNER TO restaurantqr;
```

### Step 2: create the settings file (once)

```bash
cd backend
cp .env.example .env
```

Fill in `backend/.env`:

| Setting | Meaning |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | The database connection |
| `JWT_SECRET` | Signs the login tokens. Create one with `openssl rand -hex 32`. The backend does not start without it |
| `APP_PUBLIC_BASE_URL` | The address inside every QR code |
| `SUPER_ADMIN_EMAIL`, `SUPER_ADMIN_PASSWORD` | Optional. Creates the first super administrator at startup. The password needs at least 10 characters |

These also exist, but the defaults are fine for development: `SERVER_PORT` (8080), `UPLOAD_DIR` (`uploads`), `AUTH_ATTEMPTS_PER_MINUTE` (10) and `ALLOWED_ORIGINS` (empty).

Git ignores `.env`. Never share it.

### Step 3: start the backend

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

Flyway creates the tables at the first start. Then these addresses work:

- Health check: http://localhost:8080/actuator/health
- API documentation, only with the `dev` profile: http://localhost:8080/swagger-ui.html

### Step 4: start the frontend

In a second terminal:

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173 and register a restaurant.

The frontend updates itself while you edit. After changing backend code, stop the backend with `Ctrl+C` and start it again.

### Step 5: add demo data (optional)

This fills the database with example restaurants, so you can look around without typing a menu first. Stop the backend with `Ctrl+C`, choose any password of at least 10 characters, and start it once in demo mode:

```bash
cd backend
DEMO_PASSWORD='your-own-password' mvn spring-boot:run -Dspring-boot.run.profiles=dev,demo
```

The log shows "Demo data is ready" and the address of a customer menu. All demo accounts use the password you chose:

| Log in as | You see |
|---|---|
| `owner@demo.example` | Spice Garden: 13 dishes, 6 tables, a month of orders and sales, and 6 open orders |
| `staff@demo.example` | Only the orders of Spice Garden |
| `newstaff@demo.example` | The first login of a new staff member, who must choose a password |
| `cafe@demo.example` | Blue Lotus Cafe, a separate restaurant that sees nothing of Spice Garden |

The data stays when you later start the backend normally. Starting in demo mode again puts the original photos back on the demo dishes and changes nothing else. To delete the demo restaurants and accounts, and nothing else:

```bash
DEMO_REMOVE=true mvn spring-boot:run -Dspring-boot.run.profiles=dev,demo
```

Never use the `demo` profile on a real server.

### Scan with a real phone (same Wi-Fi)

1. Find this computer's address with `hostname -I`, for example `192.168.1.20`.
2. Set `APP_PUBLIC_BASE_URL=http://192.168.1.20:5173` in `backend/.env` and restart the backend.
3. Start the frontend with `npm run dev -- --host`.
4. Open the QR codes page and scan a code from the screen.

The address is part of the QR image. Codes printed for local testing will not work after deployment.

## 5. How the parts work together

```mermaid
flowchart LR
    P[Customer's phone] --> F[React frontend]
    O[Owner's or staff browser] --> F
    F -->|JSON| S[Security filters]
    subgraph Backend[Spring Boot backend]
        S --> C[Controller]
        C --> V[Service]
        V --> R[Repository]
    end
    R --> D[(PostgreSQL)]
    V --> U[(Uploaded images)]
```

In development, the browser talks only to Vite on port 5173. Vite passes `/api` and `/files` on to the backend on port 8080, so the browser sees one website.

What happens to one request, for example when an owner saves a dish:

1. **React** checks the form, to help the user quickly.
2. **Axios** sends JSON with the access token in the `Authorization` header.
3. **Rate limiter:** login, registration, password change and ordering are counted per network address.
4. **Security filter:** checks the token's signature and age, and loads the user from the database.
5. **Controller:** checks that this user is an owner of this restaurant, and validates every field.
6. **Service:** applies the business rules inside a database transaction.
7. **Repository:** reads and writes, always limited to this restaurant.
8. The answer goes back as a **DTO**, an object made for the API. Database entities never leave the backend.
9. If anything fails, `GlobalExceptionHandler` returns the same error format every time, with a request ID that also appears in the log.

React's checks are only for convenience. **The backend checks everything again**, because anyone can change code that runs in their own browser.

## 6. Workflow: the owner sets up a restaurant

The Overview page lists what is still missing until customers can order.

| Step | Page | What happens in the background |
|---|---|---|
| 1. Register | `/register` | One transaction creates the user, the restaurant, its default settings and the owner membership. If one fails, none is saved |
| 2. Opening hours | Opening hours | Several periods per day are possible. A closing time after midnight belongs to the day the restaurant opened. No hours means closed |
| 3. Settings | Settings | Currency, timezone, tax percentage, and a switch to accept orders. Defaults: INR, Asia/Kolkata, 0% |
| 4. Profile | Profile | Name, contact details, logo and cover photo |
| 5. Categories | Categories | For example Starters. A category can be hidden, and deleted only when it has no dishes |
| 6. Dishes | Menu items | Name, price without tax, photo, and Veg, Egg or Non-veg. "Mark sold out" is one click |
| 7. Tables | Tables | For example T1 or Patio 3. A table that has orders can be deactivated but not deleted |
| 8. QR codes | QR codes | Create all missing codes at once, then download PNG or SVG, or print cards |

### Photos

The browser first shrinks a photo. The backend accepts only real JPEG or PNG images up to 5 MB, draws a completely new image from the pixels, and gives it a random name. Hidden data, such as the GPS position in a phone photo, disappears.

### What is inside a QR code

Only an address:

```text
http://localhost:5173/r/green-leaf/t/Zk3v…22 characters
                        │            └─ random token: decides restaurant and table
                        └─ restaurant name: only makes the address readable
```

- The token has 128 random bits, so it cannot be guessed. Table IDs such as 1, 2, 3 are never used.
- Menu and price changes need no new printing, because the code contains only the address.
- **Replace** creates a new token, and the old printed code stops working. Use it when a code is misused.
- The token is **not a password**. Anyone can photograph it. It only allows reading the menu and ordering at that table.

## 7. Workflow: from scan to order

```mermaid
sequenceDiagram
    actor C as Customer
    participant R as React
    participant S as Backend
    participant D as Database
    C->>R: Scan the code
    R->>S: Which restaurant and table is this token?
    R->>S: Give me the menu
    S->>D: Load by token
    S-->>R: Restaurant, table and menu
    C->>R: Add dishes, open cart, check out
    R->>S: Place order (dish IDs, quantities, Idempotency-Key)
    S->>D: One transaction: check, price, number, save
    S-->>R: Order 42
    loop Every 5 seconds
        R->>S: What is the status?
    end
```

### Menu

The phone loads the whole menu once, so searching and filtering work at once. No login code is downloaded. When a customer returns to a menu that was in the background for over a minute, it loads again, so prices are current.

### Cart

The cart is saved on the phone, separately for each QR code, for 6 hours. It stores dish IDs, quantities and notes, but **no prices**. Prices always come from the current menu.

### What the backend checks before saving

1. The QR code exists, is active and has not expired.
2. The same order was not already saved (see below).
3. The restaurant and the table are active, the restaurant accepts orders and it is open now, in its own timezone.
4. This table has fewer than 20 orders in the last 10 minutes.
5. Every dish belongs to this restaurant and is available.
6. The total, **calculated from database prices**, equals what the customer saw. If a price changed, the customer sees the new total and decides again.

The browser never sends item prices, and the total it sends is only compared, never saved.

### Calculating the total

```text
2 × Paneer Tikka at ₹240.00   = ₹480.00
Tax 5% (rounded once, at the end) = ₹24.00
Total                          = ₹504.00
```

Money uses `BigDecimal` in Java and `NUMERIC` in PostgreSQL. `double` is never used, because it cannot store 0.1 exactly.

### No double orders

A phone may send an order and lose the connection before the answer arrives. The customer then presses the button again. To stay safe:

1. The browser creates one random **idempotency key** per checkout and keeps it until the order is confirmed.
2. The backend locks the QR code's row, so a second request has to wait.
3. If an order with this key exists, the backend returns that order instead of creating another.
4. The database also refuses two orders with the same key in one restaurant.

### Saving the order

One transaction saves the order, its items, its first status and its number. Each restaurant counts from 1 every day. A counter row in the database gives out the numbers, so two simultaneous orders never get the same one.

Each item stores a **copy** of the dish name, category and price. Old orders stay correct when the menu changes.

## 8. Workflow: the restaurant handles the order

```mermaid
stateDiagram-v2
    [*] --> NEW
    NEW --> ACCEPTED: Accept
    NEW --> REJECTED: Reject
    NEW --> CANCELLED: Customer or staff
    ACCEPTED --> PREPARING: Start preparing
    ACCEPTED --> CANCELLED
    PREPARING --> READY: Mark ready
    PREPARING --> CANCELLED
    READY --> SERVED: Mark served
    SERVED --> COMPLETED: Paid, complete
```

- The live page has three columns: New, In the kitchen, and Ready and served. The longest waiting order is first.
- It asks for changes every 5 seconds, also in a background tab. A sound for new orders can be switched on.
- Rejecting or cancelling needs a reason, which the customer sees.
- A customer can cancel only while the order is NEW.
- The customer's page shows each step with its time.
- Payment happens at the restaurant. "Paid, complete" finishes the order.

**Only the steps in the diagram are possible.** They are listed in one place, `OrderStatus.java`. A step such as NEW to SERVED is refused.

**Two people press at the same time.** Each order has a version number that grows with every change, and the browser sends the version it saw. The first change wins. The second person gets a message to check the order again, so nobody overwrites a colleague's decision.

Every change is stored with its time and, for owners and staff, the user who made it.

## 9. Workflow: reports

Only owners see reports: sales, completed orders, average order, sales by day or month, most ordered dishes, and categories.

- Only **COMPLETED** orders count as sales.
- A day is a day **at the restaurant**. The date is saved with each order, using the restaurant's timezone.
- Total sales include tax. Sales per dish and category are before tax.
- PostgreSQL adds up the numbers, so the backend never loads thousands of orders into memory.

The Overview page shows today's sales and completed orders, open orders and the most ordered dishes of the last 7 days. It refreshes every 15 seconds. Staff see only the order counts there.

## 10. Workflow: staff accounts

1. The owner creates an account with a temporary password and tells the staff member.
2. At the first login, the staff member can do nothing except choose their own password.
3. After that, they can see and handle orders.
4. The owner can deactivate them, which works immediately, or set a new temporary password.

An owner cannot reset the password of a person who also uses the account in another restaurant. Otherwise they could take over that access.

## 11. Workflow: platform administrator

The first administrator is created at startup from `SUPER_ADMIN_EMAIL` and `SUPER_ADMIN_PASSWORD`. No page or public API can create one. An existing ordinary account with that email is never promoted.

After login they see `/platform`:

- **Restaurants:** search, and switch a restaurant on or off. Customers can still read the menu of a switched-off restaurant, but cannot order.
- **Users:** search, and switch an account on or off. A switched-off user is stopped at once.
- **Totals:** restaurants, users and today's orders.

## 12. Login and sessions

| | Access token | Refresh token |
|---|---|---|
| Purpose | Proves who sends a request | Gets a new access token |
| Valid for | 15 minutes | 7 days, renewed with each use |
| Stored in the browser | In memory only | In a cookie that JavaScript cannot read |
| Stored in the database | No | Only as a hash |

1. At login, the backend compares the password with its BCrypt hash and returns both tokens.
2. When the access token expires, the frontend quietly gets a new one and repeats the request.
3. Each refresh token works once and is replaced. If an old one appears again later, it may be stolen, so that whole session ends.
4. Reloading the page restores the session through the cookie.
5. Logout ends the session on the server. Changing the password ends all of the user's sessions.

The token contains only the user's ID. Roles are read from the database on every request, so removing a staff member works immediately.

## 13. Keeping restaurants apart

All restaurants share the same tables, and restaurant data carries a `restaurant_id`. Four layers protect it:

1. **Membership:** the ID in the address is only a request. The database decides whether this user belongs to that restaurant.
2. **Role:** each action requires owner or member.
3. **Queries:** every search includes the restaurant, for example `WHERE id = 500 AND restaurant_id = 1`.
4. **Database rules:** foreign keys that include the restaurant refuse links between two restaurants.

Example: the owner of restaurant 1 tries to edit dish 500, which belongs to restaurant 2. Layers 1 and 2 allow the request, because they own restaurant 1. Layer 3 finds no dish 500 in restaurant 1 and answers **404 Not found**.

Outsiders get 404 and not 403, so they cannot find out which restaurants exist. Members with the wrong role get 403.

Customers have no membership. The QR token alone decides their restaurant, and the order API accepts no restaurant ID.

## 14. Other security measures

| Risk | Protection |
|---|---|
| Password guessing | 10 attempts per minute per network address, shared by login, registration and password change |
| Fake orders | 60 per minute per network address, 20 per table in 10 minutes, and staff accept each order |
| Changed prices | The backend calculates every total |
| SQL injection | Values are always passed as parameters |
| Harmful scripts (XSS) | React escapes text; tokens are not in `localStorage` |
| Requests from other websites (CSRF) | Tokens in a header; the cookie is `SameSite=Strict` |
| Harmful uploads | Images are decoded and redrawn; at most two at once |
| Huge requests | At most 1 MB of JSON |
| Leaked details | Errors show no internal information; details go to the log |
| A forgotten check | A test lists every endpoint and fails if one is unprotected |

Known limits and the checklist for deployment are in sections 14 and 16 of the [blueprint](docs/BLUEPRINT.md).

## 15. Database

```mermaid
erDiagram
    USERS ||--o{ RESTAURANT_USERS : "belongs to"
    RESTAURANTS ||--o{ RESTAURANT_USERS : "has team"
    RESTAURANTS ||--|| RESTAURANT_SETTINGS : has
    RESTAURANTS ||--o{ CATEGORIES : has
    CATEGORIES ||--o{ MENU_ITEMS : contains
    RESTAURANTS ||--o{ RESTAURANT_TABLES : has
    RESTAURANT_TABLES ||--o{ QR_CODES : "identified by"
    RESTAURANT_TABLES ||--o{ ORDERS : receives
    ORDERS ||--|{ ORDER_ITEMS : contains
    ORDERS ||--|{ ORDER_STATUS_HISTORY : records
    MENU_ITEMS ||--o{ ORDER_ITEMS : "sold as"
```

| Table | Holds |
|---|---|
| `users`, `roles` | Accounts and the role names |
| `refresh_tokens` | Hashes of session tokens |
| `restaurants`, `restaurant_settings`, `restaurant_working_hours` | Profile, settings, opening hours |
| `restaurant_users` | Who works where, and with which role |
| `categories`, `menu_items` | The menu. Deleted rows are only marked, because old orders refer to them |
| `restaurant_tables`, `qr_codes` | Tables and their codes, including replaced ones |
| `orders`, `order_items`, `order_status_history` | Orders, their dishes and every status change |
| `order_counters` | The last order number of each restaurant and day |

The tables are created by the files in `backend/src/main/resources/db/migration`. **Never edit a migration that has already run.** Add a new one, starting with `V5__`.

## 16. API overview

All addresses start with `/api/v1`. `{rid}` is the restaurant ID.

| Area | Addresses | Access |
|---|---|---|
| Login | `/auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout` | Public |
| Account | `/auth/me`, `/auth/change-password` | Logged in |
| Customer menu | `/public/qr/{token}`, `/public/qr/{token}/menu` | Public |
| Customer orders | `/public/orders`, `/public/orders/{publicId}`, `…/cancel` | Public |
| Restaurants | `/restaurants`, `/restaurants/{rid}` | Logged in; own restaurants only |
| Orders | `/restaurants/{rid}/orders` | Owner, staff |
| Menu | `/restaurants/{rid}/categories`, `…/menu-items` | Staff read, owner changes |
| Tables | `/restaurants/{rid}/tables` | Staff read, owner changes |
| Settings | `/restaurants/{rid}/settings`, `…/working-hours` | Staff read, owner changes |
| QR codes, staff, reports | `/restaurants/{rid}/qr-codes`, `…/staff`, `…/reports` | Owner |
| Platform | `/admin/restaurants`, `/admin/users`, `/admin/statistics` | Super administrator |

| Answer | Meaning |
|---|---|
| 200, 201, 204 | Worked; created; worked with nothing to return |
| 400 | A value is wrong |
| 401 | Not logged in, or the token expired |
| 403 | Your role may not do this |
| 404 | Not found, or not your restaurant |
| 409 | Does not fit the current state, for example a changed price |
| 410 | The QR code no longer works |
| 429 | Too many attempts |

Every error has the same shape. The frontend reacts to `code` and shows `message`:

```json
{
  "timestamp": "2026-12-25T10:15:30Z",
  "status": 409,
  "code": "PRICE_CHANGED",
  "message": "Prices have changed. Please check the new total and order again.",
  "path": "/api/v1/public/orders",
  "requestId": "f795a5e2-efe8-4b2a-abb9-1e171398b0b6",
  "fieldErrors": []
}
```

## 17. Project folders

```text
qrgenerator/
├── README.md                    this file
├── docs/BLUEPRINT.md            full design
├── backend/
│   ├── .env                     your private settings (not in Git)
│   ├── uploads/                 uploaded images (not in Git)
│   └── src/
│       ├── main/java/com/restaurantqr/
│       │   ├── auth/            register, login, sessions
│       │   ├── security/        access rules, tokens, rate limits
│       │   ├── user/            accounts and roles
│       │   ├── restaurant/      profile, settings, opening hours
│       │   ├── staff/           staff accounts
│       │   ├── menu/            categories and dishes
│       │   ├── table/           tables
│       │   ├── qr/              QR tokens and images
│       │   ├── publicmenu/      what a scan returns
│       │   ├── order/           ordering and order status
│       │   ├── report/          sales reports
│       │   ├── platform/        super administrator
│       │   ├── demo/            example data, only with the demo profile
│       │   ├── common/          errors, image storage, shared helpers
│       │   └── config/          general configuration
│       ├── main/resources/      application.yml, database migrations
│       └── test/                backend tests
└── frontend/
    ├── src/
    │   ├── api/                 one file per backend area
    │   ├── routes/              addresses and page access
    │   ├── context/             login, selected restaurant, cart
    │   ├── hooks/               loading data, polling, forms
    │   ├── components/          buttons, fields, page frames
    │   ├── features/customer/   menu, cart, checkout, order tracking
    │   ├── features/admin/      owner and staff pages
    │   ├── features/platform/   administrator pages
    │   ├── features/auth/       login, registration, account
    │   └── utils/               money, dates, validation
    └── tests/e2e/               browser tests
```

Inside each backend feature:

| Folder | Task |
|---|---|
| `controller` | Receives requests and checks access |
| `service` | Business rules and transactions |
| `repository` | Database queries |
| `entity` | Java classes for the tables |
| `dto` | The shape of requests and answers |

Good files to read first: `PublicOrderService.java` (placing an order), `RestaurantAccessService.java` (who may enter), `CartContext.jsx` (the cart) and `usePolling.js` (live updates).

## 18. Tests

```bash
cd backend && mvn test             # rules, API, security and database; needs Docker
cd frontend && npm test            # screens and calculations
cd frontend && npm run test:e2e    # the whole app in Chrome; needs Docker and Google Chrome
npx playwright show-report         # results of the browser tests (run in frontend/)
```

Run each line from the project's main folder, except the last.

| Kind | Checks |
|---|---|
| Backend | Totals, status steps, opening hours, permissions, isolation between restaurants, simultaneous orders |
| Frontend | Menu, cart, checkout, tracking, forms, error messages |
| Browser | The full journey from registration to the first sale, lost connections, changed prices, and every owner and customer page |

No test touches your development database. Backend tests use a temporary PostgreSQL in Docker. Browser tests start their own database, backend and frontend on ports 15432, 18080 and 15173 and do not read `.env`, so the development app can keep running.

## 19. Making a change

Example: adding a "spicy" mark to dishes.

1. **Database:** add `V5__add_spicy_to_menu_items.sql` with `ALTER TABLE menu_items ADD COLUMN spicy BOOLEAN NOT NULL DEFAULT FALSE;`
2. **Entity:** add the field to `MenuItem.java`.
3. **DTOs:** add it to the menu item request and response, and to `PublicMenu.java` for customers.
4. **Service:** copy the value in `MenuItemService.apply`.
5. **Frontend:** add a checkbox in `ItemEditorPage.jsx` and show it in `MenuItemCard.jsx`.
6. **Tests:** update the menu tests, then run all three suites.
7. Restart the backend, so Flyway runs the new migration.

A new restaurant endpoint needs `@PreAuthorize` and a line in `TenantIsolationTest`.

## 20. Common problems

| Problem | Solution |
|---|---|
| "no password was provided" when the backend starts | Set `DB_PASSWORD` in `backend/.env`, and start from the `backend` folder |
| The backend stops with a message about `JWT_SECRET` | Set it to at least 32 characters |
| Port 8080 is busy | Start the backend with `SERVER_PORT=8081 mvn …` and the frontend with `BACKEND_URL=http://localhost:8081 npm run dev` |
| "Cannot reach the server" in the browser | Start the backend |
| A new endpoint returns 404 | Restart the backend |
| The phone cannot open the scanned address | Follow [Scan with a real phone](#scan-with-a-real-phone-same-wi-fi), and check that the firewall allows port 5173 |
| Customers see "closed" | Check the opening hours and the timezone |
| "Too many attempts" at login | Wait one minute |
| Flyway reports a checksum mismatch | An old migration was edited. Undo the edit and add a new migration |

## 21. What is not built yet

| Feature | Note |
|---|---|
| Deployment with Docker and HTTPS | Next, when wanted |
| Password reset and email verification | Recommended before real use |
| Online payment | Customers pay at the restaurant |
| Instant updates with WebSocket | Pages ask every 5 seconds instead |
| Subscriptions | Only needed to charge restaurants |

## 22. Glossary

| Word | Meaning |
|---|---|
| API | The addresses through which the frontend talks to the backend |
| DTO | An object made only for sending data |
| Endpoint | One API address with a method such as GET or POST |
| Entity | A Java class that represents a database table |
| Hash | A one-way fingerprint; the original cannot be read back |
| Idempotency key | A random ID that makes repeating a request safe |
| JWT | A signed token that proves who is logged in |
| Migration | A numbered file that changes the database structure |
| Polling | Asking the server again every few seconds |
| Slug | The readable name in an address, such as `green-leaf` |
| Tenant | One customer of a shared platform; here, one restaurant |
| Transaction | Several database changes that succeed or fail together |
