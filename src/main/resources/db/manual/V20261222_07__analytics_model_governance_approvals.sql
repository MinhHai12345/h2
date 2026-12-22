CREATE TABLE model_promotion_approvals (
  id BIGINT NOT NULL AUTO_INCREMENT,
  provider VARCHAR(40) NOT NULL,
  model_version VARCHAR(40) NOT NULL,
  season_id BIGINT NOT NULL,
  minimum_sample_size INT NOT NULL,
  requested_by VARCHAR(100) NOT NULL,
  reason VARCHAR(1000) NOT NULL,
  status VARCHAR(20) NOT NULL,
  reviewed_by VARCHAR(100) NULL,
  review_reason VARCHAR(1000) NULL,
  requested_at DATETIME(6) NOT NULL,
  reviewed_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  INDEX idx_model_promotion_approval_provider_status (provider, status),
  INDEX idx_model_promotion_approval_requested_at (requested_at)
);
