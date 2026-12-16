# Database schema migration adoption

## Purpose

Prepare the H2 application for controlled Flyway adoption without changing the
runtime schema-management behavior or assuming that an existing database is empty.

## Current repository state (reviewed 2026-12-16)

- Spring Boot 3.4.5, Java 17, MySQL.
- Flyway Core and the MySQL Flyway module are already dependencies.
- `spring.flyway.enabled` is currently `false`.
- Flyway location is configured as `classpath:db/migration`, but there are no
  versioned scripts in that directory.
- Hibernate currently uses `ddl-auto: update`.
- Quartz uses JDBC storage and `spring.quartz.jdbc.initialize-schema: always`.
- Eight incremental SQL scripts are stored in `src/main/resources/db/manual`.

## Existing incremental SQL inventory

| Script | Schema change |
| --- | --- |
| `V20261207_01__content_draft_revisions.sql` | Adds content draft revision and analytics timestamp columns; replaces the generation unique index. |
| `V20261207_02__publication_performance_snapshots.sql` | Creates publication performance observations and their publication foreign key. |
| `V20261207_03__prediction_goal_evaluation_metrics.sql` | Adds expected-goal and goal-evaluation columns to prediction snapshots. |
| `V20261207_04__model_registry.sql` | Creates the model registry table. |
| `V20261207_05__model_activation_history.sql` | Creates model activation history. |
| `V20261207_06__model_monitoring_history_alerts.sql` | Creates model monitoring run and alert tables. |
| `V20261207_07__season_data_quality_executions.sql` | Creates season data-quality execution history. |
| `V20261207_08__season_data_quality_snapshots.sql` | Creates season data-quality snapshots. |

## Adoption blockers

The repository alone cannot prove which of these changes have already been run
against each deployed database. The SQL is incremental rather than a complete
initial schema. In particular:

1. Enabling Flyway with the default baseline behavior against a non-empty schema
   can fail because the schema has no Flyway history table.
2. Baseline-on-migrate does not determine which of the eight manual scripts were
   previously applied. Running a script that was already applied can fail or
   partially modify a schema.
3. Disabling Hibernate schema updates before a complete baseline migration exists
   can leave newly provisioned databases incomplete.
4. Quartz schema initialization is a separate lifecycle and must be reviewed
   independently from application-table migrations.

## Required rollout procedure

1. Take and verify a restorable database backup.
2. For each environment, record MySQL version, schema name, table list, columns,
   indexes, foreign keys, and current Quartz tables.
3. Compare the live schema against all JPA mappings and all eight SQL scripts.
   Record each script as fully applied, not applied, or partially applied.
4. Resolve partial/manual drift explicitly. Do not infer migration state from
   application version or from the presence of one table.
5. Prepare a complete initial schema migration for fresh installations, including
   application tables and the chosen Quartz schema lifecycle.
6. Choose an environment-specific Flyway baseline/adoption version only after
   steps 1-4. Document the exact baseline version and evidence for each database.
7. In a separate change, enable Flyway and change Hibernate to
   `ddl-auto: validate`. Deploy first to a disposable database restored from a
   production-like backup, then to staging, and finally to production.
8. Verify application startup, Quartz scheduling, ingestion, analytics,
   publication, and rollback/restore procedures.

## Safety decision

This change is documentation-only. It intentionally does not:

- enable Flyway;
- change `ddl-auto`;
- move or execute the manual SQL scripts;
- modify Quartz initialization;
- make assumptions about the state of any live database.

Those runtime changes must be a later, separately reviewed migration after the
schema inventory and fresh-install baseline are complete.
