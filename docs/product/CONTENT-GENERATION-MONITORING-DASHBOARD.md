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

## LLM cost and token intelligence

`GET /api/fb/content/generation/cost-intelligence?from=...&to=...`

The report provides:
- Observed cost, cost coverage, prompt/completion token counts and provider/model cost breakdown.
- Independent prompt-token and completion-token coverage, each calculated as runs with a non-null corresponding usage value / all runs.
- Complete cost total only when every generation run in the requested period has a recorded cost estimate.
- Cost per 1,000 tokens only when cost coverage and both prompt/completion token coverage are complete and the recorded token total is greater than zero.
- 30-day projection only when cost coverage is complete. Projection = observed complete cost * 30 days / exact requested-window duration.
- Optional monthly budget from `app.content.llm.monthly-budget-usd`; zero disables budget comparison.

Observed cost may be a partial subtotal and is explicitly labelled as such. It must not be interpreted as total spend when coverage is below 100%. Missing token usage is not interpreted as zero for coverage reporting. A skipped run is explicitly zero-cost and records zero prompt/completion tokens because no provider request was made. Failed requests without provider usage remain token-uncovered.

Generation-run cost estimates are calculated from configured input/output prices:
- `app.content.llm.input-cost-usd-per-1k`
- `app.content.llm.output-cost-usd-per-1k`

Cost = prompt tokens * input USD/1,000 + completion tokens * output USD/1,000. Prices are USD per 1,000 tokens. Missing provider usage or an unknown (all-zero) price configuration leaves cost unavailable rather than inventing a cost.

## Persistent alert management

- `GET /api/fb/content/generation/alerts` lists alerts; optional `status` filters by `OPEN`, `ACKNOWLEDGED` or `RESOLVED`.
- Pagination: `page` defaults to 0; `size` defaults to 50 and is limited to 100.
- `POST /api/fb/content/generation/alerts/evaluate?from=...&to=...` evaluates operational insights and persists detected alerts.
- `POST /api/fb/content/generation/alerts/{id}/acknowledge` acknowledges an active alert; requires `X-Operator`.
- `POST /api/fb/content/generation/alerts/{id}/resolve` resolves an active alert; requires `X-Operator`.

Alert identity is the unique `alert_code`. Detection uses a single MySQL `INSERT ... ON DUPLICATE KEY UPDATE` statement, so concurrent evaluations cannot create duplicate alert rows. Occurrence count is incremented atomically. A later detection reopens a resolved alert and resets its acknowledgement/resolution metadata. Optimistic locking protects operator lifecycle updates.

**Security limitation:** `X-Operator` is audit metadata supplied by the caller; it is not authentication. This repository currently has no Spring Security dependency or authenticated operator principal. Protect these mutation endpoints and the dashboard at the deployment gateway until application-level authentication/authorization is implemented. Do not expose them directly to an untrusted network.

## Platform performance and recommendations

- `GET /api/fb/publications/performance/intelligence?from=...&to=...` groups published content by evidence-backed content pillar and reports publication count, views and interaction rate.
- `GET /api/fb/publications/performance/editorial-strategy?from=...&to=...` ranks only cohorts meeting the configured minimum sample size and returns suggested formats, actions and evidence level.
- `GET /api/fb/publications/performance/feedback-brief?from=...&to=...` provides pillar and content-revision feedback with cautious interpretation guidance.

Engagement rate = (reactions + forwards + comments) / views * 100. Rates are calculated from summed interactions divided by summed views, not by averaging per-publication rates. A zero-view cohort reports 0.0%; it must be interpreted alongside the view count. Latest snapshot selection is strictly before the exclusive `to` boundary. Publication timestamps are filtered using `published_at >= from AND published_at < to`.

These reports describe observed associations. They do not establish causality and must not automatically change an active editorial strategy.

## Editorial quality intelligence

`GET /api/fb/content/drafts/{draftId}/editorial-quality` returns the deterministic score, per-dimension scores, factual blockers/warnings and actionable recommendations for a specific draft.

Editorial score = factual grounding (35%) + title quality (15%) + structure (20%) + readability (15%) + social-format fit (15%). The score is an editorial assessment, not a factual validation result. `publishableForReview` is true only when both the factual evidence gate passes and the weighted score reaches the configured threshold. Factual blockers cannot be offset by other dimensions.

## Metric semantics

- Success rate = succeeded generation runs / all generation runs. Rejected, failed and skipped attempts remain in the denominator.
- Average latency and editorial score are weighted by the number of runs that contributed the corresponding value.
- A recorded zero-cost run counts as cost-covered.
- Missing performance observations are not interpreted as zero performance.
- The system does not auto-publish, bypass editorial approval, infer revenue or establish causal impact.

## Database migration

Flyway remains disabled in this repository. Apply manual migrations in chronological order before deployment. The content-generation migrations are:
- `V20261222_01__content_generation_runs.sql`
- `V20261222_02__content_generation_intelligence.sql`
- `V20261222_03__single_active_editorial_strategy_profile.sql`
- `V20261222_03__single_active_editorial_strategy_profile.sql`

Migration 01 creates generation-run history and its draft foreign key. Its composite index begins with `draft_id`, supporting the foreign-key lookup. Migration 01 is a one-time `CREATE TABLE` script and must not be rerun after successful application. Migration 02 creates persistent alerts with a unique alert identity and status/severity indexes, plus editorial strategy profiles with a status index. Migration 02 uses `CREATE TABLE IF NOT EXISTS` so a complete prior application can be repeated safely; it does not repair a partially-created or structurally divergent table. Migration 03 adds a generated active-slot column and unique index to enforce at most one active editorial strategy profile under concurrent activation. Before applying migration 03 to an existing database, verify there is no more than one row with `status = 'ACTIVE'`; the migration is a one-time `ALTER TABLE`. Migration 03 adds a generated active-slot column and unique index to enforce at most one active editorial strategy profile under concurrent activation. Before applying migration 03 to an existing database, verify there is no more than one row with `status = 'ACTIVE'`; the migration is a one-time `ALTER TABLE`.

The older `V20261207_*` manual migrations are one-time DDL scripts and are not generally rerunnable (they include plain `CREATE TABLE`, `ALTER TABLE`, `DROP INDEX` and `ADD CONSTRAINT`). Before applying any manual migration, back up the database and inspect `INFORMATION_SCHEMA.TABLES`, `COLUMNS`, `STATISTICS` and `KEY_COLUMN_USAGE`. Do not blindly rerun a migration against a partially migrated database. Flyway remains disabled, and Hibernate `ddl-auto` is currently `update`; deployment must explicitly verify the live schema against entity mappings.

## Operational limits and remaining deployment gates

- Reporting ranges are half-open `[from, to)`.
- Maximum 93-day window protects query and response size.
- All timestamps are instants; dashboard date selection is converted to UTC boundaries.
- Cost and performance reports depend on upstream telemetry and must expose coverage explicitly.
- Application-level API authentication/authorization and a MySQL migration integration test remain required before production exposure.
