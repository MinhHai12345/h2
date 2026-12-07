# MVP-15 – Model Registry & Governance

## Scope

Maintain a provider-scoped registry of model versions and explicit lifecycle state:
- CHALLENGER: registered candidate awaiting comparative evidence and manual promotion.
- CHAMPION: currently selected model version for the provider.
- RETIRED: previously selected version retained for audit history.

## API

- `GET /api/v1/model-registry/{provider}`
- `POST /api/v1/model-registry/{provider}/challengers`
- `POST /api/v1/model-registry/{provider}/challengers/{modelVersion}/promote?seasonId={id}&minimumSampleSize=30`

Mutation endpoints require `X-Ingestion-Admin-Key` using the existing `app.ingestion.operations.api-key` setting.

## Promotion policy

Promotion is explicit and manual. The service requires:
1. A registered CHALLENGER.
2. An eligible common-sample comparison from MVP-14.
3. At least the requested number of common evaluated matches.
4. Rank 1 on Brier Score, Log Loss, goal MAE and Poisson Log Loss.

The previous CHAMPION is retired in the same transaction before the challenger becomes CHAMPION. A pessimistic lock serializes competing promotion requests for the same provider. No automatic promotion occurs.

## Important limitation

The registry is governance metadata, not a runtime algorithm loader. Registering or promoting a version does not change the calculation implementation in `MatchAnalyticsApplicationService`. A model version must be implemented and deployed in code before its label is used to generate predictions. Runtime model routing is intentionally deferred until model implementations have a common strategy interface and independently verified calculation paths.

## Database

Back up the database and execute `V20261207_04__model_registry.sql` before deploying. The project currently uses manual migrations for these MVP additions.
