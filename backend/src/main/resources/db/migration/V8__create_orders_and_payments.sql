CREATE TABLE orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_reference VARCHAR(48) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    customer_full_name VARCHAR(200) NOT NULL,
    customer_email VARCHAR(254) NOT NULL,
    customer_phone VARCHAR(40) NOT NULL,
    delivery_address TEXT NULL,
    payment_method VARCHAR(30) NOT NULL,
    order_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    payment_status VARCHAR(40) NOT NULL DEFAULT 'AWAITING_VERIFICATION',
    subtotal DECIMAL(12, 2) NOT NULL,
    delivery_fee DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    total DECIMAL(12, 2) NOT NULL,
    reservation_expires_at TIMESTAMP(6) NULL,
    stock_released_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_orders_reference UNIQUE (order_reference),
    CONSTRAINT uk_orders_idempotency UNIQUE (idempotency_key),
    CONSTRAINT chk_orders_payment_method CHECK (
        payment_method IN ('MPESA_PAYBILL', 'MPESA_TILL', 'BANK_TRANSFER', 'OTHER')
    ),
    CONSTRAINT chk_orders_status CHECK (
        order_status IN ('PENDING', 'CONFIRMED', 'PROCESSING', 'COMPLETED', 'CANCELLED')
    ),
    CONSTRAINT chk_orders_payment_status CHECK (
        payment_status IN ('PENDING', 'AWAITING_VERIFICATION', 'PAID', 'REJECTED', 'REFUNDED')
    ),
    CONSTRAINT chk_orders_amounts CHECK (
        subtotal >= 0 AND delivery_fee >= 0 AND total = subtotal + delivery_fee
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_orders_status_created ON orders (order_status, created_at);
CREATE INDEX idx_orders_payment_status ON orders (payment_status, created_at);
CREATE INDEX idx_orders_customer_email ON orders (customer_email);
CREATE INDEX idx_orders_reservation_expiry ON orders (reservation_expires_at, stock_released_at);

CREATE TABLE order_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    book_id BIGINT NOT NULL,
    book_name_snapshot VARCHAR(200) NOT NULL,
    book_slug_snapshot VARCHAR(220) NOT NULL,
    book_format_snapshot VARCHAR(20) NOT NULL,
    unit_price DECIMAL(12, 2) NOT NULL,
    quantity INT NOT NULL,
    line_total DECIMAL(12, 2) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT,
    CONSTRAINT fk_order_items_book FOREIGN KEY (book_id) REFERENCES books (id) ON DELETE RESTRICT,
    CONSTRAINT chk_order_items_format CHECK (book_format_snapshot IN ('PHYSICAL', 'DIGITAL')),
    CONSTRAINT chk_order_items_amounts CHECK (
        unit_price >= 0 AND quantity > 0 AND line_total = unit_price * quantity
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_order_items_order ON order_items (order_id);
CREATE INDEX idx_order_items_book ON order_items (book_id);

CREATE TABLE payment_records (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    status VARCHAR(40) NOT NULL,
    submitted_reference_encrypted TEXT NULL,
    confirmation_details_encrypted MEDIUMTEXT NULL,
    verified_reference_hash CHAR(64) NULL,
    verified_reference_encrypted TEXT NULL,
    rejection_reason VARCHAR(500) NULL,
    reviewed_by_user_id BIGINT NULL,
    reviewed_by_email VARCHAR(150) NULL,
    reviewed_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_payment_records_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payment_records_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT uk_payment_verified_reference UNIQUE (verified_reference_hash),
    CONSTRAINT chk_payment_records_status CHECK (
        status IN ('PENDING', 'AWAITING_VERIFICATION', 'PAID', 'REJECTED', 'REFUNDED')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_payment_records_order ON payment_records (order_id, created_at);
CREATE INDEX idx_payment_records_status ON payment_records (status, created_at);

CREATE TABLE payment_settings (
    id BIGINT NOT NULL AUTO_INCREMENT,
    method VARCHAR(30) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    public_instructions TEXT NOT NULL,
    account_name VARCHAR(150) NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    updated_by VARCHAR(150) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_payment_settings_method UNIQUE (method),
    CONSTRAINT chk_payment_settings_method CHECK (
        method IN ('MPESA_PAYBILL', 'MPESA_TILL', 'BANK_TRANSFER', 'OTHER')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO payment_settings (method, display_name, public_instructions, account_name, enabled, updated_by)
VALUES
    ('MPESA_PAYBILL', 'M-Pesa Paybill', '', NULL, FALSE, 'SYSTEM'),
    ('MPESA_TILL', 'M-Pesa Till', '', NULL, FALSE, 'SYSTEM'),
    ('BANK_TRANSFER', 'Bank transfer', '', NULL, FALSE, 'SYSTEM'),
    ('OTHER', 'Other manual payment', '', NULL, FALSE, 'SYSTEM');

CREATE TABLE order_status_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    from_status VARCHAR(30) NULL,
    to_status VARCHAR(30) NOT NULL,
    payment_status VARCHAR(40) NOT NULL,
    changed_by_user_id BIGINT NULL,
    changed_by_email VARCHAR(150) NOT NULL,
    note VARCHAR(500) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_order_status_history_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT,
    CONSTRAINT fk_order_status_history_actor FOREIGN KEY (changed_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_order_history_status CHECK (
        to_status IN ('PENDING', 'CONFIRMED', 'PROCESSING', 'COMPLETED', 'CANCELLED')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_order_status_history_order ON order_status_history (order_id, created_at);
