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
