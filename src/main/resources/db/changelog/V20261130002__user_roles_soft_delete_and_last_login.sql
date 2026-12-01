-- ================================================================
-- V20261130002__user_roles_soft_delete_and_last_login.sql
-- Multi-rol para usuarios, soft delete y último acceso
-- ================================================================

ALTER TABLE users ADD COLUMN last_login_at TIMESTAMP;
ALTER TABLE users ADD COLUMN deleted_at TIMESTAMP;

CREATE TABLE user_roles (
    user_id UUID        NOT NULL,
    role    VARCHAR(20) NOT NULL,

    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_user_roles_role CHECK (role IN ('ADMIN', 'OPERADOR'))
);

INSERT INTO user_roles (user_id, role)
SELECT id, role
FROM users;

ALTER TABLE users DROP COLUMN role;

CREATE INDEX idx_users_is_active ON users(is_active);
CREATE INDEX idx_users_deleted_at ON users(deleted_at);
CREATE INDEX idx_user_roles_role ON user_roles(role);
