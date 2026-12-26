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
