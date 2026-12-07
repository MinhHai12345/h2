# Season Match Statistics Coverage

## Purpose

Assess whether persisted match statistics are complete enough for pre-match analytics. This endpoint is read-only and does not fetch provider data, modify match records, or trigger analytics rebuilds.

## Endpoint

`GET /api/v1/seasons/{seasonId}/match-statistics/coverage?provider=SOFASCORE`

Example:

`GET /api/v1/seasons/123/match-statistics/coverage?provider=SOFASCORE`

## Coverage rules

- The report considers canonical matches with status `FINISHED`.
- A match is eligible for coverage percentages only when both canonical scores are present, matching the analytics history eligibility rule.
- Finished matches missing either score are reported separately and excluded from the denominator.
- A match has statistics when the selected provider has persisted match-statistic rows for that match.
- Expected-goals coverage requires the `ALL / expectedGoals` statistic and non-null numeric values for both teams.
- Numeric zero is a valid observation and is not treated as missing.
- The report identifies each eligible match missing home and/or away expected goals.

## Separation of responsibilities

The existing SofaScore match-detail ingestion flow remains responsible for fetching and persisting statistics. This coverage endpoint only reads canonical matches and stored statistics. Run the existing match-detail synchronization before assessing coverage, then run the season analytics refresh after the required historical observations are available.

No new ingestion or backfill behavior is introduced by this feature.
