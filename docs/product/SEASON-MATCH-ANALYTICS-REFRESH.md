# Season Match Analytics Refresh

## Purpose

Match synchronization and analytics calculation are separate operations.

- `POST /api/v1/ingestion/sofascore/matches/sync` synchronizes current-season fixtures and results only.
- `POST /api/v1/seasons/{seasonId}/match-analytics/rebuild-upcoming` calculates pre-match analytics for future fixtures already persisted in the canonical season.

This separation keeps match ingestion focused on provider data and allows analytics to be rerun after historical match statistics have been synchronized.

## Request

```http
POST /api/v1/seasons/123/match-analytics/rebuild-upcoming?provider=SOFASCORE
X-Ingestion-Admin-Key: <INGESTION_ADMIN_API_KEY>
```

The endpoint uses the existing `app.ingestion.operations.api-key` configuration. It returns HTTP 503 when the key is not configured and HTTP 401 when the supplied key is invalid.

## Selection rules

Only matches satisfying both conditions are refreshed:

- canonical status is `NOT_STARTED`;
- kickoff time is later than the refresh request time.

Finished, in-progress, postponed, cancelled, suspended, abandoned, unknown, and stale scheduled fixtures are excluded.

Each selected fixture is processed independently. One fixture failure does not stop the remaining fixtures.

## Result

The response reports:

- `attemptedMatches`: number of selected future fixtures;
- `readyMatches`: fixtures with sufficient historical observations;
- `insufficientDataMatches`: fixtures persisted with `INSUFFICIENT_DATA`, without fabricated xG or probabilities;
- `failedMatches`: fixtures whose calculation failed;
- per-match status, computation timestamp, missing-data reason, or error.

## Data integrity

The existing match analytics calculation only considers matches that:

- belong to the same canonical season;
- have `FINISHED` status and both scores present;
- kicked off strictly before the target fixture;
- involve either the target home or away team.

Expected-goals observations are read only for those historical match IDs and only from the selected provider's `ALL / expectedGoals` statistic.

The refresh endpoint does not modify match records and is not called implicitly by match synchronization. Run it after match results and match statistics are available.
