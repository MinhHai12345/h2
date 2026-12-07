CREATE TABLE model_registry_entries (
    id BIGINT NOT NULL AUTO_INCREMENT,
    provider VARCHAR(40) NOT NULL,
    model_version VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL,
    description VARCHAR(500) NULL,
    promoted_at DATETIME(6) NULL,
    retired_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_model_registry_provider_version UNIQUE (provider, model_version),
    INDEX idx_model_registry_provider_status (provider, status)
);
