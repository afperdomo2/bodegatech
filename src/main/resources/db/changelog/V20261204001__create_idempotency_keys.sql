-- ================================================================
-- V20261204001__create_idempotency_keys.sql
-- Claves de idempotencia para POST: reintentar sin duplicar el efecto
-- ================================================================

CREATE TABLE idempotency_keys (
    user_id         UUID         NOT NULL,
    method          VARCHAR(10)  NOT NULL,
    path            VARCHAR(200) NOT NULL,
    idempotency_key VARCHAR(64)  NOT NULL,
    request_hash    VARCHAR(64)  NOT NULL,
    status          VARCHAR(12)  NOT NULL,
    response_code   INTEGER,
    response_body   JSONB,
    created_at      TIMESTAMP    NOT NULL DEFAULT now(),
    expires_at      TIMESTAMP    NOT NULL,

    CONSTRAINT pk_idempotency_keys PRIMARY KEY (user_id, method, path, idempotency_key),
    CONSTRAINT fk_idempotency_keys_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_idempotency_keys_status
        CHECK (status IN ('PROCESSING', 'COMPLETED', 'FAILED')),
    CONSTRAINT chk_idempotency_keys_state
        CHECK ((status = 'PROCESSING' AND response_code IS NULL)
            OR (status IN ('COMPLETED', 'FAILED') AND response_code IS NOT NULL)),
    CONSTRAINT chk_idempotency_keys_key_format
        CHECK (idempotency_key ~ '^[A-Za-z0-9._-]{1,64}$')
);

CREATE INDEX idx_idempotency_keys_expires_at ON idempotency_keys(expires_at);
