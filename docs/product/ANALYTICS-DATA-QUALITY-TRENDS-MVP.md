# MVP-26 – Data Quality Trend & Historical Analysis

## API

`GET /api/v1/seasons/{seasonId}/analytics-data-quality/trends?days=30`

Requires `X-Ingestion-Admin-Key`. The requested window is 1–365 days; default is 30.

## Data semantics

Trend points are derived from persisted `SeasonDataQualityExecution` records, grouped by UTC start date. The API reports daily execution outcomes, preview versus execution counts, statistics synchronization rate, analytics READY rate, failure counts and average execution duration.

Statistics synchronization rate is `statisticsSynchronized / statisticsCandidates * 100`. Analytics READY rate is `analyticsReady / analyticsCandidates * 100`. These rates use execution-mode records only; dry-run previews are counted separately and excluded from the rates because they intentionally do not mutate or rebuild data.

These are remediation execution metrics, not a historical snapshot of whole-season xG coverage or analytics coverage. The current whole-season assessment remains available from the data-quality endpoint/dashboard. Historical coverage snapshots are not fabricated from execution counters.

## Bounded query

The repository fetches at most the latest 501 executions in the requested window, returns at most 500, and sets `truncated=true` when the sample cap is reached. Latest records are selected first and then sorted chronologically for the response. Daily rates are weighted from summed numerators and denominators, not averages of individual execution percentages.

## Safety

- Read-only endpoint; no remediation, backfill, analytics rebuild, retry or model activation.
- No database migration; uses execution history introduced in MVP-24.
- UTC calendar-day grouping is explicit and independent of server timezone.
