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
