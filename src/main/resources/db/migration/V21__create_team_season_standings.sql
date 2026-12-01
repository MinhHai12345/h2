CREATE TABLE team_season_standings (
    id BIGINT NOT NULL AUTO_INCREMENT,
    season_id BIGINT NOT NULL,
    team_id BIGINT NOT NULL,
    provider VARCHAR(40) NOT NULL,
    table_type VARCHAR(20) NOT NULL,
    group_name VARCHAR(120) NOT NULL,
    position INT NOT NULL,
    matches_played INT NULL,
    wins INT NULL,
    draws INT NULL,
    losses INT NULL,
    goals_for INT NULL,
    goals_against INT NULL,
    goal_difference INT NULL,
    points INT NULL,
    promotion VARCHAR(160) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_team_season_standings_season
        FOREIGN KEY (season_id) REFERENCES seasons (id) ON DELETE CASCADE,
    CONSTRAINT fk_team_season_standings_team
        FOREIGN KEY (team_id) REFERENCES teams (id),
    CONSTRAINT ck_team_season_standings_position CHECK (position > 0),
    CONSTRAINT ck_team_season_standings_matches CHECK (matches_played IS NULL OR matches_played >= 0),
    CONSTRAINT ck_team_season_standings_points CHECK (points IS NULL OR points >= 0),
    CONSTRAINT uk_team_season_standing_source
        UNIQUE (season_id, team_id, provider, table_type, group_name),
    INDEX idx_team_season_standing_position
        (season_id, provider, table_type, position),
    INDEX idx_team_season_standing_team
        (team_id, season_id)
) ENGINE=InnoDB;
