-- Run once before deploying the revision-aware Content Draft application.
-- Flyway is currently disabled in application.yml, so this migration is intentionally manual.
ALTER TABLE content_drafts
    ADD COLUMN revision INT NOT NULL DEFAULT 1 AFTER template_version;

ALTER TABLE content_drafts
    ADD COLUMN analytics_computed_at DATETIME(6) NULL AFTER revision;

UPDATE content_drafts draft
JOIN match_analytics analytics ON analytics.id = draft.analytics_id
SET draft.analytics_computed_at = analytics.computed_at
WHERE draft.analytics_computed_at IS NULL;

ALTER TABLE content_drafts
    MODIFY COLUMN analytics_computed_at DATETIME(6) NOT NULL;

ALTER TABLE content_drafts
    DROP INDEX uk_content_draft_generation;

ALTER TABLE content_drafts
    ADD CONSTRAINT uk_content_draft_revision
    UNIQUE (match_id, provider, model_version, template_version, revision);
