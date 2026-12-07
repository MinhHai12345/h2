CREATE TABLE season_data_quality_snapshots (
    id BIGINT NOT NULL AUTO_INCREMENT,
    execution_id BIGINT NOT NULL,
    season_id BIGINT NOT NULL,
    provider VARCHAR(30) NOT NULL,
    captured_at DATETIME(6) NOT NULL,
    status VARCHAR(30) NOT NULL,
    total_matches INT NOT NULL,
    finished_matches INT NOT NULL,
    finished_matches_missing_scores INT NOT NULL,
    score_completeness_percentage DECIMAL(7,2) NOT NULL,
    eligible_finished_matches INT NOT NULL,
    matches_with_expected_goals_for_both_teams INT NOT NULL,
    matches_missing_expected_goals INT NOT NULL,
    expected_goals_coverage_percentage DECIMAL(7,2) NOT NULL,
    matches_with_analytics INT NOT NULL,
    ready_analytics INT NOT NULL,
    insufficient_analytics INT NOT NULL,
    matches_without_analytics INT NOT NULL,
    analytics_coverage_percentage DECIMAL(7,2) NOT NULL,
    ready_analytics_percentage DECIMAL(7,2) NOT NULL,
    total_issue_count INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_data_quality_snapshot_execution (execution_id),
    KEY idx_data_quality_snapshot_season_time (season_id, provider, captured_at),
    CONSTRAINT fk_data_quality_snapshot_execution
        FOREIGN KEY (execution_id) REFERENCES season_data_quality_executions (id),
    CONSTRAINT chk_data_quality_snapshot_counters CHECK (
        total_matches >= 0
        AND finished_matches >= 0
        AND finished_matches_missing_scores >= 0
        AND eligible_finished_matches >= 0
        AND matches_with_expected_goals_for_both_teams >= 0
        AND matches_missing_expected_goals >= 0
        AND matches_with_analytics >= 0
        AND ready_analytics >= 0
        AND insufficient_analytics >= 0
        AND matches_without_analytics >= 0
        AND total_issue_count >= 0
    )
);
