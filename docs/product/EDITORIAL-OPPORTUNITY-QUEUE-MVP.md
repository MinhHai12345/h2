# MVP-28 — Editorial Opportunity Queue

## Objective

Help an editor decide which upcoming matches should enter the content production workflow. The queue reuses persisted, READY Match Analytics and does not scrape providers, calculate new statistics, or generate content as a side effect.

## API

`GET /api/fb/content/opportunities?provider=SOFASCORE&limit=20`

Optional parameters:
- `from`: inclusive ISO-8601 instant; defaults to the current application time.
- `to`: inclusive ISO-8601 instant; defaults to seven days after `from`.
- `limit`: 1–100; defaults to 20.

The requested window must start at or after the current application time, end after its start, and span no more than 31 days.

## Selection and ordering

- Only analytics with status `READY` are eligible.
- Only matches with kickoff inside the requested future window are eligible.
- The database first retrieves at most 1,000 candidates ordered by Match Attractiveness Index descending, then kickoff ascending. The application calculates priority for this bounded candidate set before applying the requested response limit.
- Draft state is loaded for the entire candidate set in one repository query, scoped to match, provider, model version and template version. The latest revision is selected per match/model pair to avoid per-match query growth and cross-model draft selection.
- The final queue is ordered by an explainable editorial production-priority score, descending, then kickoff ascending.
- Results are bounded by the requested limit.
- The API exposes the model version and analytics calculation timestamp so the editor can trace the source calculation.

The MAI band is descriptive: HIGH (75–100), MEDIUM (50–74.999…), STANDARD (below 50), or UNAVAILABLE. It is not a probability or a guarantee of audience performance.

### Editorial production-priority score

The response also exposes `editorialPriorityScore` (0–100, one decimal) and `priorityReasons`. This is an operational heuristic for sequencing the editorial team's work, not a prediction of views, engagement or revenue.

`score = 0.65 × normalized MAI + 0.35 × kickoff urgency`

- MAI is bounded to 0–100; a missing MAI contributes zero.
- Kickoff urgency is 100 within 6 hours, 90 within 24 hours, 75 within 48 hours, 60 within 72 hours, 40 within 7 days, and 20 beyond 7 days.
- Reason codes explain high/medium MAI, kickoff proximity and draft state.
- A future iteration may calibrate the weights against observed publication outcomes. Until then, do not interpret the score as an audience-demand or monetization forecast.

## Production next action

The queue inspects the latest draft for the same match, provider, model version and template version. It recommends one of:
- `GENERATE_DRAFT`
- `SUBMIT_FOR_REVIEW`
- `EDITORIAL_REVIEW`
- `PUBLISH_APPROVED_DRAFT`
- `GENERATE_NEW_REVISION`
- `WAIT_FOR_DATA`

The queue does not approve, publish, or mutate any draft.

## Constraints

- Read-only use case; no schema migration required.
- No new external provider calls.
- Existing evidence, review, publication-readiness and delivery safeguards remain authoritative.
- The queue ranks editorial candidates using MAI and kickoff time only. It does not claim to predict views, shares, or revenue.
