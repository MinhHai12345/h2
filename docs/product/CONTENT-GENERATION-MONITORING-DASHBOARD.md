# Content Generation Intelligence Dashboard

## Dashboard

Open `/content-generation-monitoring.html` after starting the Spring Boot application. The same-origin dashboard combines generation operations, LLM cost telemetry, persistent alerts, platform performance cohorts and evidence-based editorial recommendations. It has no external JavaScript or chart-library dependency.

## Generation monitoring API

`GET /api/fb/content/generation/monitoring`

Optional ISO-8601 query parameters:
- `from`: inclusive start timestamp.
- `to`: exclusive end timestamp; defaults to the current application clock.
- If `from` is omitted, the report defaults to the previous 30 days.
- Maximum reporting window is 93 days.

The response contains overall generation totals, success rate, token usage, weighted average latency and editorial score, provider/model breakdown, daily status trend and published-content performance grouped by channel.

## LLM cost intelligence

`GET /api/fb/content/generation/cost-intelligence?from=...&to=...`

The report provides:
- Observed cost, cost coverage, prompt/completion tokens and provider/model cost breakdown.
- Complete cost total only when every generation run in the requested period has a recorded cost estimate.
- Cost per 1,000 tokens and 30-day projection only when cost telemetry is complete.
- Optional monthly budget from `app.content.llm.monthly-budget-usd`; zero disables budget comparison.

Observed cost may be a partial subtotal and is explicitly labelled as such. It must not be interpreted as total spend when coverage is below 100%. The monthly projection scales the complete observed cost by the requested window's day count; it is an operational estimate, not an invoice.

Generation-run cost estimates are calculated from the configured input/output price:
- `app.content.llm.input-cost-usd-per-1k`
- `app.content.llm.output-cost-usd-per-1k`

Prices are USD per 1,000 tokens. Missing provider usage or a zero/unknown price configuration leaves the run cost unavailable rather than inventing a cost.

## Persistent alert management

- `GET /api/fb/content/generation/alerts` lists alerts; optional `status` filters by `OPEN`, `ACKNOWLEDGED` or `RESOLVED`.
- `POST /api/fb/content/generation/alerts/evaluate?from=...&to=...` evaluates operational insights and persists detected alerts.
- `POST /api/fb/content/generation/alerts/{id}/acknowledge` acknowledges an active alert; requires `X-Operator`.
- `POST /api/fb/content/generation/alerts/{id}/resolve` resolves an active alert; requires `X-Operator`.

Alerts retain first/last detection timestamps, occurrence count, severity, recommendation and operator lifecycle metadata. A later detection reopens a resolved alert and resets its acknowledgement/resolution metadata.

## Platform performance and recommendations

- `GET /api/fb/publications/performance/intelligence?from=...&to=...` groups published content by evidence-backed content pillar and reports publication count, views and interaction rate.
- `GET /api/fb/publications/performance/editorial-strategy?from=...&to=...` ranks only cohorts meeting the configured minimum sample size and returns suggested formats, actions and evidence level.
- `GET /api/fb/publications/performance/feedback-brief?from=...&to=...` provides pillar and content-revision feedback with cautious interpretation guidance.

These reports describe observed associations. They do not establish causality and must not automatically change an active editorial strategy.

## Editorial quality intelligence

`GET /api/fb/content/drafts/{draftId}/editorial-quality` returns the deterministic score, per-dimension scores, factual blockers/warnings and actionable recommendations for a specific draft. The factual evidence gate remains mandatory and cannot be overridden by the weighted editorial score.


Editorial evaluation now returns a deterministic weighted score across:
- Factual grounding (35%)
- Title quality (15%)
- Structure (20%)
- Readability (15%)
- Social-format fit (15%)

The evaluation includes actionable recommendations for dimensions below the quality threshold. The existing evidence validator and draft quality gate remain mandatory; a high editorial score cannot override failed factual validation.

## Metric semantics

- Success rate = succeeded generation runs / all generation runs. Rejected, failed and skipped attempts remain in the denominator.
- Average latency and editorial score are weighted by the number of runs that contributed the corresponding value.
- A recorded zero-cost run counts as cost-covered.
- Engagement rate = (reactions + forwards + comments) / views * 100.
- Publication metrics use the latest observation strictly before the exclusive `to` boundary for each publication.
- Missing performance observations are not interpreted as zero performance.
- The system does not auto-publish, bypass editorial approval, infer revenue or establish causal impact.

## Database migration

Flyway remains disabled in this repository. Apply manual migrations in order before deployment:
- `V20261222_01__content_generation_runs.sql`
- `V20261222_02__content_generation_intelligence.sql`

The second migration creates `content_generation_alerts` and `editorial_strategy_profiles`, including lifecycle/version fields and indexes.

## Operational limits

- Reporting ranges are half-open `[from, to)`.
- Maximum 93-day window protects query and response size.
- All timestamps are instants; dashboard date selection is converted to UTC boundaries.
- Cost and performance reports depend on complete upstream telemetry and must expose coverage explicitly.
