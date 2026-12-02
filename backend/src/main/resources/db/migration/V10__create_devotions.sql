CREATE TABLE devotions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(240) NOT NULL,
    slug VARCHAR(260) NOT NULL,
    devotion_date DATE NOT NULL,
    content MEDIUMTEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    published_at TIMESTAMP(6) NULL,
    created_by VARCHAR(150) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_by VARCHAR(150) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_devotions_slug UNIQUE (slug),
    CONSTRAINT chk_devotions_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'UNPUBLISHED', 'ARCHIVED')),
    CONSTRAINT chk_devotions_published_date CHECK (status <> 'PUBLISHED' OR published_at IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_devotions_status_date ON devotions (status, devotion_date);
CREATE INDEX idx_devotions_publication_date ON devotions (published_at, devotion_date);
CREATE INDEX idx_devotions_title ON devotions (title);
