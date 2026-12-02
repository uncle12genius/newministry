
ALTER TABLE roles
    ADD COLUMN is_system BOOLEAN NOT NULL DEFAULT FALSE AFTER description;

-- Align initial default role names to SUPER_ADMIN, ADMIN, CONTENT_MANAGER, BOOKSTORE_MANAGER
UPDATE roles SET name = 'SUPER_ADMIN', description = 'Full system, user, role, invitation, and ministry administration', is_system = TRUE
WHERE name = 'ROLE_SUPER_ADMIN';

UPDATE roles SET name = 'ADMIN', description = 'Ministry operations, content, and bookstore administration', is_system = TRUE
WHERE name = 'ROLE_ADMIN';

UPDATE roles SET name = 'CONTENT_MANAGER', description = 'Manages devotions, sermons, and media gallery content', is_system = TRUE
WHERE name = 'ROLE_EDITOR';

UPDATE roles SET name = 'BOOKSTORE_MANAGER', description = 'Manages book categories, books, orders, and payment verification', is_system = TRUE
WHERE name = 'ROLE_MEMBER';

-- Ensure all 4 default roles exist even if database was initialized differently
INSERT IGNORE INTO roles (name, description, is_system, created_by, updated_by)
VALUES
    ('SUPER_ADMIN', 'Full system, user, role, invitation, and ministry administration', TRUE, 'SYSTEM', 'SYSTEM'),
    ('ADMIN', 'Ministry operations, content, and bookstore administration', TRUE, 'SYSTEM', 'SYSTEM'),
    ('CONTENT_MANAGER', 'Manages devotions, sermons, and media gallery content', TRUE, 'SYSTEM', 'SYSTEM'),
    ('BOOKSTORE_MANAGER', 'Manages book categories, books, orders, and payment verification', TRUE, 'SYSTEM', 'SYSTEM');

-- 2. Migrate users.role_id -> user_roles join table (many-to-many) and add is_protected flag
CREATE TABLE user_roles (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    assigned_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_user_roles_role_id ON user_roles (role_id);

INSERT INTO user_roles (user_id, role_id)
SELECT id, role_id FROM users WHERE role_id IS NOT NULL;

ALTER TABLE users
    ADD COLUMN is_protected BOOLEAN NOT NULL DEFAULT FALSE AFTER status;

-- Protect any bootstrapped SUPER_ADMIN user already present
UPDATE users u
JOIN user_roles ur ON ur.user_id = u.id
JOIN roles r ON r.id = ur.role_id
SET u.is_protected = TRUE
WHERE r.name = 'SUPER_ADMIN';

ALTER TABLE users DROP FOREIGN KEY fk_users_role;
DROP INDEX idx_users_role_id ON users;
ALTER TABLE users DROP COLUMN role_id;

-- 3. Replace seed permissions with complete granular Module 3 permissions
DELETE FROM role_permissions;
DELETE FROM permissions;

INSERT INTO permissions (code, description, created_by, updated_by)
VALUES
    ('DASHBOARD_VIEW', 'View administration dashboard metrics and summaries', 'SYSTEM', 'SYSTEM'),
    ('USER_VIEW', 'View administrative user accounts and activity', 'SYSTEM', 'SYSTEM'),
    ('USER_INVITE', 'Invite new administrative users via email', 'SYSTEM', 'SYSTEM'),
    ('USER_UPDATE', 'Update administrative user details and role assignments', 'SYSTEM', 'SYSTEM'),
    ('USER_SUSPEND', 'Suspend, reactivate, or deactivate administrative user accounts', 'SYSTEM', 'SYSTEM'),
    ('USER_DELETE', 'Delete administrative user accounts where permitted', 'SYSTEM', 'SYSTEM'),
    ('ROLE_VIEW', 'View system and custom roles and assigned permissions', 'SYSTEM', 'SYSTEM'),
    ('ROLE_CREATE', 'Create custom administrative roles', 'SYSTEM', 'SYSTEM'),
    ('ROLE_UPDATE', 'Update custom role details and permission assignments', 'SYSTEM', 'SYSTEM'),
    ('ROLE_DELETE', 'Delete unused custom roles', 'SYSTEM', 'SYSTEM'),
    ('BOOK_CATEGORY_VIEW', 'View bookstore categories', 'SYSTEM', 'SYSTEM'),
    ('BOOK_CATEGORY_CREATE', 'Create bookstore categories', 'SYSTEM', 'SYSTEM'),
    ('BOOK_CATEGORY_UPDATE', 'Update bookstore categories', 'SYSTEM', 'SYSTEM'),
    ('BOOK_CATEGORY_DELETE', 'Delete bookstore categories', 'SYSTEM', 'SYSTEM'),
    ('BOOK_VIEW', 'View bookstore catalog', 'SYSTEM', 'SYSTEM'),
    ('BOOK_CREATE', 'Create bookstore catalog items', 'SYSTEM', 'SYSTEM'),
    ('BOOK_UPDATE', 'Update bookstore catalog items', 'SYSTEM', 'SYSTEM'),
    ('BOOK_DELETE', 'Delete bookstore catalog items', 'SYSTEM', 'SYSTEM'),
    ('ORDER_VIEW', 'View bookstore customer orders', 'SYSTEM', 'SYSTEM'),
    ('ORDER_UPDATE', 'Update bookstore order statuses and fulfillment', 'SYSTEM', 'SYSTEM'),
    ('PAYMENT_VERIFY', 'Verify and reconcile bookstore payments', 'SYSTEM', 'SYSTEM'),
    ('DEVOTION_VIEW', 'View daily devotions', 'SYSTEM', 'SYSTEM'),
    ('DEVOTION_CREATE', 'Create daily devotions', 'SYSTEM', 'SYSTEM'),
    ('DEVOTION_UPDATE', 'Update daily devotions', 'SYSTEM', 'SYSTEM'),
    ('DEVOTION_PUBLISH', 'Publish or unpublish daily devotions', 'SYSTEM', 'SYSTEM'),
    ('DEVOTION_DELETE', 'Delete daily devotions', 'SYSTEM', 'SYSTEM'),
    ('GALLERY_VIEW', 'View media gallery items', 'SYSTEM', 'SYSTEM'),
    ('GALLERY_CREATE', 'Upload and create media gallery items', 'SYSTEM', 'SYSTEM'),
    ('GALLERY_UPDATE', 'Update media gallery items', 'SYSTEM', 'SYSTEM'),
    ('GALLERY_DELETE', 'Delete media gallery items', 'SYSTEM', 'SYSTEM'),
    ('SERMON_VIEW', 'View sermons catalog', 'SYSTEM', 'SYSTEM'),
    ('SERMON_CREATE', 'Create sermons and teaching records', 'SYSTEM', 'SYSTEM'),
    ('SERMON_UPDATE', 'Update sermons and teaching records', 'SYSTEM', 'SYSTEM'),
    ('SERMON_PUBLISH', 'Publish or unpublish sermons', 'SYSTEM', 'SYSTEM'),
    ('SERMON_DELETE', 'Delete sermons', 'SYSTEM', 'SYSTEM');

-- SUPER_ADMIN receives all 35 permissions
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.name = 'SUPER_ADMIN';

-- ADMIN receives operational/content/bookstore permissions (no USER_* or ROLE_* privilege management)
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'DASHBOARD_VIEW',
    'BOOK_CATEGORY_VIEW', 'BOOK_CATEGORY_CREATE', 'BOOK_CATEGORY_UPDATE', 'BOOK_CATEGORY_DELETE',
    'BOOK_VIEW', 'BOOK_CREATE', 'BOOK_UPDATE', 'BOOK_DELETE',
    'ORDER_VIEW', 'ORDER_UPDATE', 'PAYMENT_VERIFY',
    'DEVOTION_VIEW', 'DEVOTION_CREATE', 'DEVOTION_UPDATE', 'DEVOTION_PUBLISH', 'DEVOTION_DELETE',
    'GALLERY_VIEW', 'GALLERY_CREATE', 'GALLERY_UPDATE', 'GALLERY_DELETE',
    'SERMON_VIEW', 'SERMON_CREATE', 'SERMON_UPDATE', 'SERMON_PUBLISH', 'SERMON_DELETE'
)
WHERE r.name = 'ADMIN';

-- CONTENT_MANAGER receives dashboard + devotion, gallery, and sermon permissions
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'DASHBOARD_VIEW',
    'DEVOTION_VIEW', 'DEVOTION_CREATE', 'DEVOTION_UPDATE', 'DEVOTION_PUBLISH', 'DEVOTION_DELETE',
    'GALLERY_VIEW', 'GALLERY_CREATE', 'GALLERY_UPDATE', 'GALLERY_DELETE',
    'SERMON_VIEW', 'SERMON_CREATE', 'SERMON_UPDATE', 'SERMON_PUBLISH', 'SERMON_DELETE'
)
WHERE r.name = 'CONTENT_MANAGER';

-- BOOKSTORE_MANAGER receives dashboard + book categories, books, orders, and payment verification
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'DASHBOARD_VIEW',
    'BOOK_CATEGORY_VIEW', 'BOOK_CATEGORY_CREATE', 'BOOK_CATEGORY_UPDATE', 'BOOK_CATEGORY_DELETE',
    'BOOK_VIEW', 'BOOK_CREATE', 'BOOK_UPDATE', 'BOOK_DELETE',
    'ORDER_VIEW', 'ORDER_UPDATE', 'PAYMENT_VERIFY'
)
WHERE r.name = 'BOOKSTORE_MANAGER';

-- 4. User invitations & assigned invitation roles
CREATE TABLE user_invitations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    invited_by_user_id BIGINT NULL,
    email VARCHAR(150) NOT NULL,
    full_name VARCHAR(200) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    accepted_at TIMESTAMP(6) NULL,
    revoked_at TIMESTAMP(6) NULL,
    revoked_by_user_id BIGINT NULL,
    email_delivery_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    email_delivery_attempts INT NOT NULL DEFAULT 0,
    email_last_error VARCHAR(500) NULL,
    email_sent_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by VARCHAR(150) NOT NULL DEFAULT 'SYSTEM',
    updated_by VARCHAR(150) NOT NULL DEFAULT 'SYSTEM',
    CONSTRAINT pk_user_invitations PRIMARY KEY (id),
    CONSTRAINT uk_user_invitations_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_user_invitations_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_invitations_invited_by FOREIGN KEY (invited_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_user_invitations_revoked_by FOREIGN KEY (revoked_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_user_invitations_email ON user_invitations (email);
CREATE INDEX idx_user_invitations_status ON user_invitations (status);
CREATE INDEX idx_user_invitations_expires_at ON user_invitations (expires_at);

CREATE TABLE invitation_roles (
    invitation_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    CONSTRAINT pk_invitation_roles PRIMARY KEY (invitation_id, role_id),
    CONSTRAINT fk_invitation_roles_invitation FOREIGN KEY (invitation_id) REFERENCES user_invitations (id) ON DELETE CASCADE,
    CONSTRAINT fk_invitation_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Immutable audit logs (no cascading delete from users so audit trail survives deletion)
CREATE TABLE audit_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    actor_user_id BIGINT NULL,
    actor_email VARCHAR(150) NOT NULL,
    action VARCHAR(100) NOT NULL,
    target_type VARCHAR(60) NOT NULL,
    target_id VARCHAR(64) NOT NULL,
    summary VARCHAR(500) NOT NULL,
    details_json TEXT NULL,
    ip_address VARCHAR(45) NULL,
    trace_id VARCHAR(64) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_audit_logs PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_audit_logs_actor_user_id ON audit_logs (actor_user_id);
CREATE INDEX idx_audit_logs_action ON audit_logs (action);
CREATE INDEX idx_audit_logs_target ON audit_logs (target_type, target_id);
CREATE INDEX idx_audit_logs_created_at ON audit_logs (created_at);
