

-- 1. Granular permissions catalog
CREATE TABLE permissions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(100) NOT NULL,
    description VARCHAR(255) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by VARCHAR(150) NOT NULL DEFAULT 'SYSTEM',
    updated_by VARCHAR(150) NOT NULL DEFAULT 'SYSTEM',
    CONSTRAINT pk_permissions PRIMARY KEY (id),
    CONSTRAINT uk_permissions_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE role_permissions (
    role_id BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    CONSTRAINT pk_role_permissions PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE,
    CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES permissions (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Evolve users table to support full_name, AccountStatus, single assigned role, email_verified_at, token_version
ALTER TABLE users
    ADD COLUMN full_name VARCHAR(200) NULL AFTER email,
    ADD COLUMN status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE' AFTER password_hash,
    ADD COLUMN role_id BIGINT NULL AFTER status,
    ADD COLUMN email_verified_at TIMESTAMP(6) NULL AFTER role_id,
    ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0 AFTER last_login_at;

UPDATE users u
SET u.full_name = TRIM(CONCAT(COALESCE(u.first_name, ''), ' ', COALESCE(u.last_name, ''))),
    u.status = CASE
        WHEN u.enabled = FALSE THEN 'DEACTIVATED'
        WHEN u.account_non_locked = FALSE THEN 'SUSPENDED'
        ELSE 'ACTIVE'
    END,
    u.email_verified_at = CASE WHEN u.email_verified = TRUE THEN u.created_at ELSE NULL END,
    u.role_id = COALESCE(
        (SELECT ur.role_id FROM user_roles ur WHERE ur.user_id = u.id ORDER BY ur.role_id ASC LIMIT 1),
        (SELECT r.id FROM roles r WHERE r.name = 'ROLE_MEMBER' LIMIT 1)
    );

ALTER TABLE users
    MODIFY COLUMN full_name VARCHAR(200) NOT NULL,
    MODIFY COLUMN role_id BIGINT NOT NULL,
    ADD CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE RESTRICT;

DROP INDEX idx_users_enabled ON users;
CREATE INDEX idx_users_status ON users (status);
CREATE INDEX idx_users_role_id ON users (role_id);

ALTER TABLE users
    DROP COLUMN first_name,
    DROP COLUMN last_name,
    DROP COLUMN enabled,
    DROP COLUMN account_non_locked,
    DROP COLUMN email_verified;

DROP TABLE user_roles;

-- 3. Refresh tokens (hashed SHA-256, rotation family tracking)
CREATE TABLE refresh_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    family_id VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    revoked_at TIMESTAMP(6) NULL,
    replaced_by_token_hash VARCHAR(64) NULL,
    created_by_ip VARCHAR(45) NULL,
    user_agent VARCHAR(512) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_family_id ON refresh_tokens (family_id);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens (expires_at);

-- 4. Single-use password reset tokens (hashed SHA-256)
CREATE TABLE password_reset_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    used_at TIMESTAMP(6) NULL,
    requested_ip VARCHAR(45) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_password_reset_tokens PRIMARY KEY (id),
    CONSTRAINT uk_password_reset_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_password_reset_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_password_reset_tokens_user_id ON password_reset_tokens (user_id);
CREATE INDEX idx_password_reset_tokens_expires_at ON password_reset_tokens (expires_at);

-- 5. Seed granular permissions
INSERT INTO permissions (code, description, created_by, updated_by)
VALUES
    ('DASHBOARD_VIEW', 'View administration dashboard analytics', 'SYSTEM', 'SYSTEM'),
    ('USERS_READ', 'View administrator and member accounts', 'SYSTEM', 'SYSTEM'),
    ('USERS_WRITE', 'Create, update, suspend, or deactivate accounts', 'SYSTEM', 'SYSTEM'),
    ('ROLES_MANAGE', 'Manage roles and permission assignments', 'SYSTEM', 'SYSTEM'),
    ('INVITATIONS_MANAGE', 'Send, resend, and revoke administrator invitations', 'SYSTEM', 'SYSTEM'),
    ('BOOKS_READ', 'View bookstore catalog and categories', 'SYSTEM', 'SYSTEM'),
    ('BOOKS_WRITE', 'Create, update, and remove books and categories', 'SYSTEM', 'SYSTEM'),
    ('ORDERS_MANAGE', 'View and process bookstore orders', 'SYSTEM', 'SYSTEM'),
    ('PAYMENTS_VIEW', 'View payment records and reconciliation logs', 'SYSTEM', 'SYSTEM'),
    ('DEVOTIONS_WRITE', 'Create, edit, and publish devotions', 'SYSTEM', 'SYSTEM'),
    ('SERMONS_WRITE', 'Upload, edit, and publish sermons', 'SYSTEM', 'SYSTEM'),
    ('GALLERY_WRITE', 'Upload and manage media gallery items', 'SYSTEM', 'SYSTEM'),
    ('SETTINGS_MANAGE', 'Modify system-wide configuration settings', 'SYSTEM', 'SYSTEM');

-- ROLE_SUPER_ADMIN receives all permissions
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.name = 'ROLE_SUPER_ADMIN';

-- ROLE_ADMIN receives operational permissions (excluding ROLES_MANAGE and SETTINGS_MANAGE)
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'DASHBOARD_VIEW', 'USERS_READ', 'USERS_WRITE', 'INVITATIONS_MANAGE',
    'BOOKS_READ', 'BOOKS_WRITE', 'ORDERS_MANAGE', 'PAYMENTS_VIEW',
    'DEVOTIONS_WRITE', 'SERMONS_WRITE', 'GALLERY_WRITE'
)
WHERE r.name = 'ROLE_ADMIN';

-- ROLE_EDITOR receives content and catalog read permissions
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'DASHBOARD_VIEW', 'BOOKS_READ', 'DEVOTIONS_WRITE', 'SERMONS_WRITE', 'GALLERY_WRITE'
)
WHERE r.name = 'ROLE_EDITOR';

-- ROLE_MEMBER receives public/member catalog read permission
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN ('BOOKS_READ')
WHERE r.name = 'ROLE_MEMBER';
