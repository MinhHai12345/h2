-- One-time manual migration. Before applying, verify that at most one profile is ACTIVE:
-- SELECT COUNT(*) FROM editorial_strategy_profiles WHERE status = 'ACTIVE';
-- Flyway is disabled; apply after V20261222_02__content_generation_intelligence.sql.

ALTER TABLE editorial_strategy_profiles
    ADD COLUMN active_slot TINYINT
        GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN 1 ELSE NULL END) STORED,
    ADD UNIQUE INDEX uk_editorial_strategy_profile_single_active (active_slot);
