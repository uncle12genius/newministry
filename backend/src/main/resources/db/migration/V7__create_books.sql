CREATE TABLE books (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(200) NOT NULL,
    slug VARCHAR(220) NOT NULL,
    description TEXT NULL,
    category_id BIGINT NOT NULL,
    cover_image_path VARCHAR(300) NULL,
    format VARCHAR(20) NOT NULL,
    price DECIMAL(12, 2) NOT NULL,
    available_quantity INT NULL,
    ebook_file_path VARCHAR(300) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_by VARCHAR(150) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_by VARCHAR(150) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_books_slug UNIQUE (slug),
    CONSTRAINT fk_books_category
        FOREIGN KEY (category_id) REFERENCES book_categories (id) ON DELETE RESTRICT,
    CONSTRAINT chk_books_format CHECK (format IN ('PHYSICAL', 'DIGITAL')),
    CONSTRAINT chk_books_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
    CONSTRAINT chk_books_price CHECK (price >= 0),
    CONSTRAINT chk_books_stock CHECK (
        (format = 'PHYSICAL' AND available_quantity IS NOT NULL AND available_quantity >= 0)
        OR (format = 'DIGITAL' AND available_quantity IS NULL)
    ),
    CONSTRAINT chk_books_digital_publication CHECK (
        status <> 'PUBLISHED' OR format <> 'DIGITAL' OR ebook_file_path IS NOT NULL
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_books_status_category ON books (status, category_id);
CREATE INDEX idx_books_format_status ON books (format, status);
CREATE INDEX idx_books_name ON books (name);
