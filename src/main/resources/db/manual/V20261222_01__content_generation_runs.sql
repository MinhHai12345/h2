-- Manual migration: Flyway remains disabled in this repository.
-- Apply before deploying the LLM generation-run persistence feature.
CREATE TABLE content_generation_runs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    draft_id BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL,
    provider VARCHAR(80) NULL,
    model VARCHAR(120) NULL,
    prompt_tokens INT NULL,
    completion_tokens INT NULL,
    latency_millis BIGINT NOT NULL,
    estimated_cost_usd DECIMAL(12, 6) NULL,
    quality_score INT NULL,
    failure_code VARCHAR(80) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_content_generation_runs_draft
      FOREIGN KEY (draft_id) REFERENCES content_drafts (id),
    INDEX idx_content_generation_runs_created (created_at),
    INDEX idx_content_generation_runs_draft (draft_id, created_at)
);
