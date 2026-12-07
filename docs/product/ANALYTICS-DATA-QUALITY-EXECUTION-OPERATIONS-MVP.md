# MVP-24 – Data Quality Execution History & Operations

## APIs

All endpoints require the existing `X-Ingestion-Admin-Key`:

- `GET /api/v1/analytics-data-quality/executions?seasonId=12` – latest 100 executions, optionally filtered by season.
- `GET /api/v1/analytics-data-quality/executions/{executionId}` – execution summary and serialized per-match remediation result.
- `POST /api/v1/analytics-data-quality/executions/{executionId}/retry` – create a new attempt for a failed or partially failed execution.

## Persistence

Each scheduled season execution is persisted independently with a shared execution group ID. Records include season/provider, dry-run flag, batch limit, status, attempt number, retry lineage, start/completion timestamps, statistics and analytics counters, full result JSON (including per-match statuses), and the last execution error.

Statuses:

- `RUNNING`: execution record created before invoking remediation.
- `COMPLETED`: remediation completed without per-match failures.
- `PARTIAL_FAILURE`: remediation completed but one or more statistics/analytics matches failed.
- `FAILED`: season-level remediation threw an exception.

## Retry policy

- Only `FAILED` and `PARTIAL_FAILURE` executions can be retried.
- At most three retries are allowed for each source execution.
- Retry creates a new immutable attempt and links it to the original execution; it never overwrites history.
- Retry reuses the original season, provider, batch limit and dry-run mode.
- A retry is a fresh idempotent remediation pass; it does not replay a stored provider request.

## Scheduler integration

The Quartz job delegates each configured season to the execution application service. It continues to subsequent seasons if one season fails. Quartz remains responsible for schedule timing; the application table provides durable business-level execution history.

## Migration

Apply `src/main/resources/db/manual/V20261207_07__season_data_quality_executions.sql` before enabling the scheduler or exposing these APIs.
