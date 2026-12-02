CREATE TABLE venues (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(180) NOT NULL,
    slug VARCHAR(180) NULL,
    capacity INT NULL,
    surface_type VARCHAR(40) NULL,
    opened_year INT NULL,
    latitude DOUBLE NULL,
    longitude DOUBLE NULL,
    image_url VARCHAR(500) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_venues_slug UNIQUE (slug),
    CONSTRAINT ck_venues_capacity CHECK (capacity IS NULL OR capacity >= 0),
    INDEX idx_venues_name (name)
) ENGINE=InnoDB;

CREATE TABLE coaches (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(160) NOT NULL,
    short_name VARCHAR(80) NULL,
    slug VARCHAR(180) NULL,
    date_of_birth DATE NULL,
    photo_url VARCHAR(500) NULL,
    preferred_formation VARCHAR(20) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_coaches_slug UNIQUE (slug),
    INDEX idx_coaches_name (name)
) ENGINE=InnoDB;

ALTER TABLE teams
    ADD CONSTRAINT fk_teams_venue FOREIGN KEY (venue_id) REFERENCES venues (id);

CREATE TABLE team_seasons (
    id BIGINT NOT NULL AUTO_INCREMENT,
    team_id BIGINT NOT NULL,
    season_id BIGINT NOT NULL,
    participation_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    joined_at DATE NULL,
    left_at DATE NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_team_seasons_team_season UNIQUE (team_id, season_id),
    CONSTRAINT fk_team_seasons_team FOREIGN KEY (team_id) REFERENCES teams (id),
    CONSTRAINT fk_team_seasons_season FOREIGN KEY (season_id) REFERENCES seasons (id),
    CONSTRAINT ck_team_seasons_status CHECK (participation_status IN ('ACTIVE', 'WITHDRAWN', 'COMPLETED')),
    INDEX idx_team_seasons_season (season_id),
    INDEX idx_team_seasons_team (team_id)
) ENGINE=InnoDB;

CREATE TABLE player_team_memberships (
    id BIGINT NOT NULL AUTO_INCREMENT,
    player_id BIGINT NOT NULL,
    team_id BIGINT NOT NULL,
    season_id BIGINT NULL,
    shirt_number INT NULL,
    position VARCHAR(40) NULL,
    membership_type VARCHAR(20) NOT NULL DEFAULT 'PERMANENT',
    start_date DATE NOT NULL,
    end_date DATE NULL,
    is_current BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_player_team_membership_start UNIQUE (player_id, team_id, start_date),
    CONSTRAINT fk_player_team_memberships_player FOREIGN KEY (player_id) REFERENCES players (id),
    CONSTRAINT fk_player_team_memberships_team FOREIGN KEY (team_id) REFERENCES teams (id),
    CONSTRAINT fk_player_team_memberships_season FOREIGN KEY (season_id) REFERENCES seasons (id),
    CONSTRAINT ck_player_team_memberships_shirt CHECK (shirt_number IS NULL OR shirt_number BETWEEN 1 AND 99),
    CONSTRAINT ck_player_team_memberships_type CHECK (membership_type IN ('PERMANENT', 'LOAN', 'ACADEMY')),
    CONSTRAINT ck_player_team_memberships_dates CHECK (end_date IS NULL OR end_date >= start_date),
    INDEX idx_player_memberships_player (player_id, start_date),
    INDEX idx_player_memberships_team (team_id, start_date)
) ENGINE=InnoDB;

CREATE TABLE coach_team_memberships (
    id BIGINT NOT NULL AUTO_INCREMENT,
    coach_id BIGINT NOT NULL,
    team_id BIGINT NOT NULL,
    role VARCHAR(30) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    is_current BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_coach_team_membership_start UNIQUE (coach_id, team_id, start_date),
    CONSTRAINT fk_coach_team_memberships_coach FOREIGN KEY (coach_id) REFERENCES coaches (id),
    CONSTRAINT fk_coach_team_memberships_team FOREIGN KEY (team_id) REFERENCES teams (id),
    CONSTRAINT ck_coach_team_memberships_dates CHECK (end_date IS NULL OR end_date >= start_date),
    INDEX idx_coach_memberships_team (team_id, start_date),
    INDEX idx_coach_memberships_coach (coach_id, start_date)
) ENGINE=InnoDB;
