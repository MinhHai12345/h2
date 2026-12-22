-- Manual migration: Flyway remains disabled in this repository.
-- Apply once after V20261222_01__content_generation_runs.sql.
-- IF NOT EXISTS makes a complete prior application safe to repeat; it does not repair
-- a partially-created or structurally divergent table. Verify INFORMATION_SCHEMA before use.

CREATE TABLE IF NOT EXISTS content_generation_alerts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    alert_code VARCHAR(100) NOT NULL,
    severity VARCHAR(16) NOT NULL,
    message VARCHAR(500) NOT NULL,
    recommendation VARCHAR(1000) NOT NULL,
    status VARCHAR(20) NOT NULL,
    first_detected_at DATETIME(6) NOT NULL,
    last_detected_at DATETIME(6) NOT NULL,
    occurrence_count BIGINT NOT NULL DEFAULT 1,
    acknowledged_by VARCHAR(120) NULL,
    acknowledged_at DATETIME(6) NULL,
    resolved_by VARCHAR(120) NULL,
    resolved_at DATETIME(6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_content_generation_alert_code UNIQUE (alert_code),
    INDEX idx_content_generation_alert_status (status, last_detected_at),
    INDEX idx_content_generation_alert_severity (severity, last_detected_at)
);

CREATE TABLE IF NOT EXISTS editorial_strategy_profiles (
    id BIGINT NOT NULL AUTO_INCREMENT,
    report_from DATETIME(6) NOT NULL,
    report_to DATETIME(6) NOT NULL,
    minimum_sample_size INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    payload_json TEXT NOT NULL,
    activated_by VARCHAR(120) NULL,
    activated_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_editorial_strategy_profile_status (status, id)
);
