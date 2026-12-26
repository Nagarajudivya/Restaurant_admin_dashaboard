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
