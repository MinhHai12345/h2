CREATE TABLE analytics_model_artifacts (
  id BIGINT NOT NULL AUTO_INCREMENT,
  provider VARCHAR(40) NOT NULL,
  model_version VARCHAR(40) NOT NULL,
  artifact_uri VARCHAR(1000) NOT NULL,
  sha256 CHAR(64) NOT NULL,
  framework_name VARCHAR(80) NOT NULL,
  runtime_version VARCHAR(40) NULL,
  registered_by VARCHAR(100) NOT NULL,
  registered_at DATETIME(6) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_analytics_model_artifact_provider_version UNIQUE (provider, model_version),
  INDEX idx_analytics_model_artifact_checksum (sha256)
);
