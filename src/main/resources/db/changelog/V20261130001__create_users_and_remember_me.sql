-- ================================================================
-- V20261130001__create_users_and_remember_me.sql
-- Usuarios del sistema y tokens persistentes de "recordarme"
-- ================================================================

CREATE TABLE users (
    id            UUID         NOT NULL DEFAULT gen_random_uuid(),
    name          VARCHAR(100) NOT NULL,
    email         VARCHAR(150) NOT NULL,
    password_hash TEXT         NOT NULL,
    role          VARCHAR(20)  NOT NULL DEFAULT 'OPERADOR',
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,

    created_at    TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at    TIMESTAMP    NOT NULL DEFAULT now(),
    version       BIGINT       NOT NULL DEFAULT 0,

    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT u_users_email UNIQUE (email)
);

CREATE INDEX idx_users_role ON users(role);

-- Tabla estándar de Spring Security para remember-me persistente.
-- No es una entidad JPA: la gestiona JdbcTokenRepositoryImpl.
CREATE TABLE persistent_logins (
    username  VARCHAR(150) NOT NULL,
    series    VARCHAR(64)  NOT NULL,
    token     VARCHAR(64)  NOT NULL,
    last_used TIMESTAMP    NOT NULL,

    CONSTRAINT pk_persistent_logins PRIMARY KEY (series)
);

CREATE INDEX idx_persistent_logins_username ON persistent_logins(username);
