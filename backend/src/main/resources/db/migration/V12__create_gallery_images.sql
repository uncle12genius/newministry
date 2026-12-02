CREATE TABLE gallery_images (
    id BIGINT NOT NULL AUTO_INCREMENT,
    category_id BIGINT NOT NULL,
    storage_path VARCHAR(500) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    alt_text VARCHAR(500) NOT NULL,
    caption VARCHAR(1000) NULL,
    display_order INT NOT NULL,
    uploaded_by VARCHAR(150) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_by VARCHAR(150) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_gallery_images_category
        FOREIGN KEY (category_id) REFERENCES gallery_categories (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_gallery_images_display_order CHECK (display_order >= 0),
    INDEX idx_gallery_images_category_order (category_id, display_order, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
