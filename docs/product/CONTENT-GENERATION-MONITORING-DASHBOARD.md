# Content Generation Monitoring Dashboard

## Dashboard

Open `/content-generation-monitoring.html` after starting the Spring Boot application. The responsive page includes date filters, generation KPIs, provider/model comparison, daily status trends and channel performance. It uses the same-origin monitoring API and has no external JavaScript or chart-library dependency.

## API

`GET /api/fb/content/generation/monitoring`

Optional ISO-8601 query parameters:
- `from`: inclusive start timestamp.
- `to`: exclusive end timestamp; defaults to the current application clock.
- If `from` is omitted, the report defaults to the previous 30 days.
- Maximum reporting window is 93 days.

The response contains:
- Overall generation totals, success rate, token usage, average latency, average editorial score and estimated cost.
- Provider/model breakdown with status counts, quality, latency, tokens and configured-price cost.
- Daily generation trend by status.
- Published-content performance grouped by channel, restricted to publications whose draft has a successful LLM generation in the requested window.

## Metric semantics

- Success rate = succeeded generation runs / all generation runs. Rejected, failed and skipped attempts remain in the denominator.
- Average latency and editorial score are weighted by the number of runs that contributed the corresponding value.
- Estimated cost is reported only when every run in the aggregate has a recorded cost estimate; if coverage is partial, the total is `null` rather than a misleading subtotal.
- `costCoverageRuns` and `costCoveragePercent` expose how many runs have cost estimates. A recorded zero-cost run counts as covered.
- Engagement rate = (reactions + forwards + comments) / views * 100.
- Publication metrics use the latest observation strictly before the exclusive `to` boundary for each publication, avoiding double-counting repeated snapshots.
- Published-performance data is only as complete as the configured/manual snapshot ingestion. Missing observations are not interpreted as zero performance.
- The dashboard is an operational analytics API; it does not auto-publish, change editorial approval, or infer revenue.

## Operational limits

- All timestamps are interpreted as instants; range is half-open `[from, to)`.
- Maximum 93-day window protects query and response size.
- Generation aggregates are grouped in SQL. Published performance uses a correlated latest-snapshot lookup with correlated latest-snapshot lookups.
- No schema migration is required; this feature reads the generation-run and publication-performance tables already introduced by previous modules.
