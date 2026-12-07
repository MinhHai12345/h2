# MVP-27 – Data Quality Snapshots & Historical Coverage

## Purpose

Persist immutable, point-in-time season data-quality measurements so historical coverage is based on actual observations, not reconstructed from remediation counters.

## Capture lifecycle

After every persisted season data-quality execution (completed, partial failure, failed, or dry-run), the execution application service asks the snapshot application service to assess the canonical season state and persist one snapshot. A dry-run does not mutate match/statistics/analytics data, but its snapshot still records the current state at that time.

A snapshot is linked to exactly one execution through a unique `execution_id`. Capture is idempotent: a repeated capture for the same execution returns the existing snapshot. Snapshot capture failure is logged independently and does not rewrite the already completed execution result.

## Persisted measures

- Total matches and finished matches.
- Finished matches missing final scores and score completeness percentage.
- Eligible finished matches.
- Matches with expected-goals observations for both teams, missing xG count and xG coverage percentage.
- Matches with analytics, READY/INSUFFICIENT_DATA counts, missing analytics count.
- Analytics coverage percentage and READY percentage.
- Total data-quality issue count and assessment status.

All coverage values are copied from a fresh canonical data-quality assessment at capture time. Historical values are never inferred from execution counters.

## API

`GET /api/v1/seasons/{seasonId}/analytics-data-quality/snapshots?provider=SOFASCORE&days=90`

Requires `X-Ingestion-Admin-Key`. Window is 1–365 days; default 90. The response contains chronological snapshots, first/latest snapshot, and percentage-point / issue-count changes since the first captured snapshot in the window. The query returns up to 365 latest snapshots and reports truncation.

## Safety and operations

- Read-only history API; snapshot writes happen only as part of a persisted execution.
- No provider fetch, backfill, remediation, analytics rebuild, score correction or model mutation is performed by the snapshot service.
- No automatic daily scheduler is added independently: the existing configured Quartz data-quality execution produces snapshots at its configured cadence.
- Manual SQL migration: `V20261207_08__season_data_quality_snapshots.sql`. Apply after `V20261207_07__season_data_quality_executions.sql`.
- If snapshot assessment fails, the execution remains persisted; operations should monitor the application error log and rerun the execution when appropriate.
