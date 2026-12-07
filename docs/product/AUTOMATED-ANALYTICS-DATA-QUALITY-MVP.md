# MVP-23 – Automated Analytics Data Quality Scheduler

## Configuration

The Quartz job is opt-in and disabled by default:

```yaml
app:
  analytics:
    data-quality:
      job:
        enabled: false
        cron: "0 30 3 * * ?"
        run-on-startup: false
        season-ids: []
        limit: 200
        dry-run: true
```

Environment overrides use Spring Boot relaxed binding, for example:

- `APP_ANALYTICS_DATA_QUALITY_JOB_ENABLED=true`
- `APP_ANALYTICS_DATA_QUALITY_JOB_CRON=0 30 3 * * ?`
- `APP_ANALYTICS_DATA_QUALITY_JOB_SEASON_IDS=10,20`
- `APP_ANALYTICS_DATA_QUALITY_JOB_LIMIT=200`
- `APP_ANALYTICS_DATA_QUALITY_JOB_DRY_RUN=true`

A configured season list and a valid Quartz cron expression are required when enabled. Batch size must be 1–500.

## Execution

- The job runs configured canonical season IDs sequentially.
- It reuses `SeasonAnalyticsDataQualityRemediationApplicationService`; no new provider client or analytics formula is introduced.
- A failure in one season does not stop other seasons.
- Quartz `@DisallowConcurrentExecution` prevents overlapping executions of this job identity.
- The job requests recovery so Quartz can recover an interrupted execution after scheduler restart.
- `run-on-startup` optionally triggers one immediate execution after registration.
- The recurring trigger uses the configured cron and skips missed fire times rather than starting a burst of catch-up executions.

## Safety

- Scheduler is disabled by default.
- `dry-run=true` is the default and does not fetch provider statistics or rebuild analytics.
- Actual synchronization and analytics rebuilding require explicit `dry-run=false`.
- The same per-season batch limit applies to historical statistics and analytics candidates.
- Only SOFASCORE is currently supported by the remediation service.
- This scheduler does not synchronize fixtures, change scores, promote models, or publish content.

## Operational note

This MVP emits per-season outcomes to application logs and lets Quartz own the schedule/execution state. Persistent domain-level execution history, retry policies, and operator APIs are reserved for the next operations increment.
