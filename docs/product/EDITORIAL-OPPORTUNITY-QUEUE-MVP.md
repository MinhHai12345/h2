# MVP-28 — Editorial Opportunity Queue

## Objective

Help an editor decide which upcoming matches should enter the content production workflow. The queue reuses persisted, READY Match Analytics and does not scrape providers, calculate new statistics, or generate content as a side effect.

## API

`GET /api/fb/content/opportunities?provider=SOFASCORE&limit=20`

Optional parameters:
- `from`: inclusive ISO-8601 instant; defaults to the current application time.
- `to`: exclusive-by-convention reporting boundary supplied as an instant; defaults to seven days after `from`.
- `limit`: 1–100; defaults to 20.

The requested window must start at or after the current application time, end after its start, and span no more than 31 days.

## Selection and ordering

- Only analytics with status `READY` are eligible.
- Only matches with kickoff inside the requested future window are eligible.
- The database orders opportunities by Match Attractiveness Index descending, then kickoff ascending.
- Results are bounded by the requested limit.
- The API exposes the model version and analytics calculation timestamp so the editor can trace the source calculation.

The MAI band is descriptive: HIGH (75–100), MEDIUM (50–74.999…), STANDARD (below 50), or UNAVAILABLE. It is not a probability or a guarantee of audience performance.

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
