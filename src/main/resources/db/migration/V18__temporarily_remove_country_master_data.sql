ALTER TABLE leagues
    DROP FOREIGN KEY fk_leagues_country,
    DROP COLUMN country_id;

ALTER TABLE teams
    DROP FOREIGN KEY fk_teams_country,
    DROP INDEX uk_teams_country_name,
    DROP COLUMN country_id;

-- Keep the countries table temporarily to preserve existing reference data.
