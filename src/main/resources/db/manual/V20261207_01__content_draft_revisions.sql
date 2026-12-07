-- Run once before deploying the revision-aware Content Draft application.
-- Flyway is currently disabled in application.yml, so this migration is intentionally manual.
ALTER TABLE content_drafts
    ADD COLUMN revision INT NOT NULL DEFAULT 1 AFTER template_version;

-- Existing drafts predate snapshot timestamp tracking. Keep this NULL so the next
-- generation creates a new revision instead of incorrectly treating the mutable
-- current analytics row as the original source snapshot.
ALTER TABLE content_drafts
    ADD COLUMN analytics_computed_at DATETIME(6) NULL AFTER revision;

ALTER TABLE content_drafts
    DROP INDEX uk_content_draft_generation;

ALTER TABLE content_drafts
    ADD CONSTRAINT uk_content_draft_revision
    UNIQUE (match_id, provider, model_version, template_version, revision);
