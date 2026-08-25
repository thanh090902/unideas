-- V3: gio hang, don hang, thanh toan (carts, cart_items, orders, order_items, payments)

CREATE TABLE carts (
    id            BIGSERIAL PRIMARY KEY,
    user_id       BIGINT NOT NULL UNIQUE REFERENCES users (id),
    created_at    TIMESTAMP NOT NULL,
    updated_at    TIMESTAMP NOT NULL
);

CREATE TABLE cart_items (
    id                     BIGSERIAL PRIMARY KEY,
    cart_id                BIGINT NOT NULL REFERENCES carts (id),
    course_id              BIGINT NOT NULL REFERENCES courses (id),
    unit_price_snapshot    NUMERIC(10, 2) NOT NULL,
    added_at               TIMESTAMP NOT NULL,
    CONSTRAINT uq_cart_items_cart_course UNIQUE (cart_id, course_id)
);

CREATE INDEX idx_cart_items_cart_id ON cart_items (cart_id);

CREATE TABLE orders (
    id                    BIGSERIAL PRIMARY KEY,
    uuid                  UUID NOT NULL UNIQUE,
    user_id               BIGINT NOT NULL REFERENCES users (id),
    status                VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    total_amount          NUMERIC(10, 2) NOT NULL,
    currency              VARCHAR(3) NOT NULL,
    payment_provider      VARCHAR(20) NOT NULL DEFAULT 'STRIPE',
    provider_session_id   VARCHAR(255),
    created_at            TIMESTAMP NOT NULL,
    paid_at               TIMESTAMP
);

CREATE INDEX idx_orders_uuid ON orders (uuid);
CREATE INDEX idx_orders_user_id ON orders (user_id);
CREATE INDEX idx_orders_status ON orders (status);
CREATE INDEX idx_orders_provider_session_id ON orders (provider_session_id);

CREATE TABLE order_items (
    id                        BIGSERIAL PRIMARY KEY,
    order_id                  BIGINT NOT NULL REFERENCES orders (id),
    course_id                 BIGINT NOT NULL REFERENCES courses (id),
    course_title_snapshot     VARCHAR(200) NOT NULL,
    unit_price                NUMERIC(10, 2) NOT NULL,
    CONSTRAINT uq_order_items_order_course UNIQUE (order_id, course_id)
);

CREATE INDEX idx_order_items_order_id ON order_items (order_id);

CREATE TABLE payments (
    id                             BIGSERIAL PRIMARY KEY,
    order_id                       BIGINT NOT NULL REFERENCES orders (id),
    provider_payment_intent_id     VARCHAR(255),
    amount                         NUMERIC(10, 2) NOT NULL,
    currency                       VARCHAR(3) NOT NULL,
    status                         VARCHAR(20) NOT NULL DEFAULT 'INITIATED',
    raw_webhook_payload            TEXT,
    created_at                     TIMESTAMP NOT NULL
);

CREATE INDEX idx_payments_order_id ON payments (order_id);

-- order_items gio da ton tai - noi FK con thieu tu V2 (enrollments.order_item_id).
ALTER TABLE enrollments
    ADD CONSTRAINT fk_enrollments_order_item FOREIGN KEY (order_item_id) REFERENCES order_items (id);
