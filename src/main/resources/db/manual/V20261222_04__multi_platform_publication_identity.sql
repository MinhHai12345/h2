-- Platform-neutral provider identity and bounded automatic retry scheduling.
ALTER TABLE publications
    ADD COLUMN provider_platform VARCHAR(32) NULL,
    ADD COLUMN provider_post_id VARCHAR(255) NULL,
    ADD COLUMN next_retry_at DATETIME(6) NULL;
ALTER TABLE publication_attempts
    ADD COLUMN provider_platform VARCHAR(32) NULL,
    ADD COLUMN provider_post_id VARCHAR(255) NULL;
UPDATE publications SET provider_platform='TELEGRAM',provider_post_id=CAST(telegram_message_id AS CHAR)
WHERE telegram_message_id IS NOT NULL AND provider_post_id IS NULL;
UPDATE publication_attempts SET provider_platform='TELEGRAM',provider_post_id=CAST(telegram_message_id AS CHAR)
WHERE telegram_message_id IS NOT NULL AND provider_post_id IS NULL;
CREATE INDEX idx_publications_provider_post ON publications(provider_platform,provider_post_id);
CREATE INDEX idx_publications_retry_due ON publications(status,next_retry_at);
CREATE INDEX idx_publication_attempts_provider_post ON publication_attempts(provider_platform,provider_post_id);
