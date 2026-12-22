-- Recovery controls for abandoned idempotency reservations and manual retry cycles.
ALTER TABLE publication_idempotency
    ADD COLUMN lease_expires_at DATETIME(6) NULL;

UPDATE publication_idempotency
SET lease_expires_at = created_at
WHERE publication_id IS NULL;

CREATE INDEX idx_publication_idempotency_lease
    ON publication_idempotency(publication_id, lease_expires_at);

ALTER TABLE publications
    ADD COLUMN retry_cycle_start_attempt INT NOT NULL DEFAULT 0;
