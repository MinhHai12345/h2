# MVP-25 – Data Quality Operations Dashboard

## Endpoint

`GET /api/v1/seasons/{seasonId}/analytics-data-quality/operations?provider=SOFASCORE`

Requires the existing `X-Ingestion-Admin-Key` header.

## Dashboard sections

- Current season data-quality report, blockers and issue details.
- Latest 100 execution records: completed, partial failure, failed and running counts.
- Completion rate, calculated as COMPLETED / terminal executions.
- Average duration for executions with both start and completion timestamps.
- Latest execution timestamp/status and latest 10 execution summaries.
- Open and acknowledged model-monitoring alert counts.
- Counts of issue codes in the returned issue-detail sample.

The execution history is explicitly a bounded latest-100 sample, not an all-time aggregate. The underlying quality report retains its existing 50-issue detail cap and total issue count.

## Safety and behavior

- Read-only: does not trigger statistics backfill, analytics rebuild, retries or model changes.
- No database migration.
- Dashboard is protected by the existing ingestion operations API key.
- Empty execution history yields zero completion rate and null average duration.
- Average duration excludes incomplete or invalid negative-duration records.

## Monitoring domain correction

The existing monitoring-run entity previously referenced the application-layer monitoring enum and report type. This change moves the persisted status to a domain enum and maps monitoring report fields in the application service, preserving the existing database enum values.
