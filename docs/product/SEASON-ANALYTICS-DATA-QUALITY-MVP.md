# MVP-21 – Season Analytics Data Quality & Readiness

## Endpoint

`GET /api/v1/seasons/{seasonId}/analytics-data-quality?provider=SOFASCORE`

Read-only report that combines canonical match completeness, historical expected-goals statistics coverage and generated analytics snapshots.

## Report dimensions

- Match inventory: total and finished matches, finished matches missing one or both scores, score completeness percentage.
- Historical statistics: finished matches with complete scores, matches with expected-goals observations for both teams, missing expected-goals count and coverage.
- Analytics generation: matches with snapshots, READY snapshots, INSUFFICIENT_DATA snapshots, matches without snapshots, coverage and READY rate.
- Blockers and issue details: deterministic data-quality codes with match identifiers and team labels. Issue detail is capped at 50 records; aggregate counts remain complete.

## Status semantics

- `COMPLETE`: no detected completeness blockers in the report dimensions.
- `NEEDS_ATTENTION`: usable finished-match history exists, but one or more data/analytics gaps remain.
- `INSUFFICIENT_DATA`: no finished matches with complete scores are available, or the season has no synchronized matches.

Percentages use the relevant dimension denominator and return 0.00 when the denominator is zero. Numeric expected-goals value zero is valid and is not treated as missing.

## Operational constraints

- GET is read-only; no provider fetch, data repair, statistics backfill, analytics rebuild or model activation is triggered.
- Uses the existing season statistics coverage service and canonical match/analytics repositories.
- No schema migration is required.
