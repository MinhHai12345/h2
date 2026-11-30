ALTER TABLE players
    DROP INDEX idx_players_country_code,
    DROP COLUMN country_code,
    DROP COLUMN country_name;
