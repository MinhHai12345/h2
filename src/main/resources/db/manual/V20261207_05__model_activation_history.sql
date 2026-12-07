CREATE TABLE model_activation_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    provider VARCHAR(40) NOT NULL,
    previous_model_version VARCHAR(40) NULL,
    active_model_version VARCHAR(40) NOT NULL,
    action VARCHAR(20) NOT NULL,
    actor VARCHAR(100) NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    season_id BIGINT NULL,
    evaluated_match_sample_size INT NULL,
    activated_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_model_activation_provider_time (provider, activated_at)
);
