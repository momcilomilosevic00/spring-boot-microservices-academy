--liquibase formatted sql
--changeset academy:002
CREATE TABLE idempotency_keys (
    request_key varchar(128) CONSTRAINT pk_idempotency_keys PRIMARY KEY,
    fingerprint varchar(64) NOT NULL,
    order_id bigint NOT NULL,
    expires_at timestamptz NOT NULL,
    CONSTRAINT chk_fingerprint_length CHECK (length(fingerprint) = 64)
);
CREATE INDEX idx_idempotency_expiry
    ON idempotency_keys (expires_at, request_key);
