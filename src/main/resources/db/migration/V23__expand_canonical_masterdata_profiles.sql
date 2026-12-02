ALTER TABLE leagues
    ADD COLUMN short_name VARCHAR(80) NULL,
    ADD COLUMN display_name VARCHAR(160) NULL,
    ADD COLUMN slug VARCHAR(180) NULL,
    ADD COLUMN logo_url VARCHAR(500) NULL,
    ADD COLUMN description VARCHAR(500) NULL,
    ADD COLUMN competition_type VARCHAR(40) NULL,
    ADD COLUMN gender VARCHAR(20) NULL,
    ADD COLUMN age_group VARCHAR(20) NULL,
    ADD COLUMN tier INT NULL,
    ADD COLUMN founded_year INT NULL,
    ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE,
    ADD UNIQUE INDEX uk_leagues_slug (slug);

UPDATE leagues SET display_name = name WHERE display_name IS NULL;

ALTER TABLE seasons
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PLANNED',
    ADD COLUMN is_current BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE teams
    ADD COLUMN code VARCHAR(80) NULL,
    ADD COLUMN short_name VARCHAR(80) NULL,
    ADD COLUMN display_name VARCHAR(160) NULL,
    ADD COLUMN slug VARCHAR(180) NULL,
    ADD COLUMN abbreviation VARCHAR(20) NULL,
    ADD COLUMN logo_url VARCHAR(500) NULL,
    ADD COLUMN team_type VARCHAR(30) NOT NULL DEFAULT 'CLUB',
    ADD COLUMN gender VARCHAR(20) NULL,
    ADD COLUMN founded_year INT NULL,
    ADD COLUMN venue_id BIGINT NULL,
    ADD COLUMN website VARCHAR(300) NULL,
    ADD COLUMN primary_color VARCHAR(20) NULL,
    ADD COLUMN secondary_color VARCHAR(20) NULL,
    ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE,
    ADD UNIQUE INDEX uk_teams_code (code),
    ADD UNIQUE INDEX uk_teams_slug (slug);

UPDATE teams SET display_name = name WHERE display_name IS NULL;

ALTER TABLE players
    MODIFY COLUMN position VARCHAR(40) NULL,
    MODIFY COLUMN slug VARCHAR(180) NULL,
    ADD COLUMN first_name VARCHAR(80) NULL,
    ADD COLUMN last_name VARCHAR(80) NULL,
    ADD COLUMN known_name VARCHAR(120) NULL,
    ADD COLUMN date_of_birth DATE NULL,
    ADD COLUMN height_cm INT NULL,
    ADD COLUMN weight_kg DECIMAL(5,2) NULL,
    ADD COLUMN preferred_foot VARCHAR(10) NULL,
    ADD COLUMN primary_position VARCHAR(40) NULL,
    ADD COLUMN secondary_position VARCHAR(40) NULL,
    ADD COLUMN photo_url VARCHAR(500) NULL,
    ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

UPDATE players SET primary_position = position WHERE primary_position IS NULL;
