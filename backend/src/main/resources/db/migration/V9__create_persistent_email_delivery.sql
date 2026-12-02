CREATE TABLE email_delivery_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    idempotency_key VARCHAR(191) NOT NULL,
    notification_type VARCHAR(40) NOT NULL,
    recipient VARCHAR(254) NOT NULL,
    related_order_id BIGINT NULL,
    related_invitation_id BIGINT NULL,
    payload_encrypted LONGTEXT NULL,
    delivery_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    last_attempt_at TIMESTAMP(6) NULL,
    sent_at TIMESTAMP(6) NULL,
    last_error_code VARCHAR(80) NULL,
    last_error_message VARCHAR(500) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_email_delivery_idempotency UNIQUE (idempotency_key),
    CONSTRAINT fk_email_delivery_order FOREIGN KEY (related_order_id) REFERENCES orders (id) ON DELETE RESTRICT,
    CONSTRAINT fk_email_delivery_invitation FOREIGN KEY (related_invitation_id) REFERENCES user_invitations (id) ON DELETE SET NULL,
    CONSTRAINT chk_email_delivery_status CHECK (
        delivery_status IN ('PENDING', 'PROCESSING', 'SMTP_ACCEPTED', 'FAILED', 'CANCELLED')
    ),
    CONSTRAINT chk_email_delivery_attempts CHECK (attempt_count >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_email_delivery_work
    ON email_delivery_logs (delivery_status, next_attempt_at, created_at);
CREATE INDEX idx_email_delivery_order
    ON email_delivery_logs (related_order_id, created_at);
CREATE INDEX idx_email_delivery_recipient
    ON email_delivery_logs (recipient, created_at);
CREATE INDEX idx_email_delivery_type
    ON email_delivery_logs (notification_type, created_at);

ALTER TABLE order_items
    ADD COLUMN ebook_file_path_snapshot VARCHAR(300) NULL AFTER book_format_snapshot;

UPDATE order_items oi
JOIN books b ON b.id = oi.book_id
   SET oi.ebook_file_path_snapshot = b.ebook_file_path
 WHERE oi.book_format_snapshot = 'DIGITAL';

CREATE TABLE ebook_download_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    token_hash CHAR(64) NOT NULL,
    order_id BIGINT NOT NULL,
    order_item_id BIGINT NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    download_count INT NOT NULL DEFAULT 0,
    max_downloads INT NOT NULL DEFAULT 5,
    revoked_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_ebook_download_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_ebook_download_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ebook_download_order_item FOREIGN KEY (order_item_id) REFERENCES order_items (id) ON DELETE RESTRICT,
    CONSTRAINT chk_ebook_download_counts CHECK (
        download_count >= 0 AND max_downloads > 0 AND download_count <= max_downloads
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_ebook_download_order ON ebook_download_tokens (order_id, expires_at);
