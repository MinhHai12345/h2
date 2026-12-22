-- Durable operational records for publication delivery.
ALTER TABLE publications
    ADD COLUMN dead_lettered_at DATETIME(6) NULL,
    ADD COLUMN dead_letter_reason VARCHAR(500) NULL,
    ADD COLUMN retry_cycle_start_attempt INT NOT NULL DEFAULT 0;

CREATE TABLE publication_audit_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    publication_id BIGINT NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    previous_status VARCHAR(32) NULL,
    new_status VARCHAR(32) NULL,
    provider_platform VARCHAR(32) NULL,
    attempt_number INT NULL,
    actor VARCHAR(120) NULL,
    reason VARCHAR(500) NULL,
    occurred_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NULL,
    updated_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_publication_audit_publication FOREIGN KEY (publication_id) REFERENCES publications(id),
    INDEX idx_publication_audit_publication_time (publication_id, occurred_at)
);

CREATE TABLE publication_idempotency (
    id BIGINT NOT NULL AUTO_INCREMENT,
    idempotency_key VARCHAR(128) NOT NULL,
    request_fingerprint CHAR(64) NOT NULL,
    publication_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NULL,
    lease_expires_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_publication_idempotency_key UNIQUE (idempotency_key),
    CONSTRAINT fk_publication_idempotency_publication FOREIGN KEY (publication_id) REFERENCES publications(id),
    INDEX idx_publication_idempotency_lease (publication_id, lease_expires_at)
);

CREATE INDEX idx_publications_dead_letter ON publications(status, dead_lettered_at);
