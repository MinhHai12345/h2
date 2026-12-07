# MVP-20 – Analytics Operations Dashboard API

## Endpoint

`GET /api/v1/seasons/{seasonId}/analytics-operations?provider=SOFASCORE`

Read-only aggregation for one season and data provider.

## Response sections

- **Champion**: active model version, description and promotion timestamp.
- **Latest monitoring**: latest persisted monitoring run, status, evaluated sample count, Brier and expected-goals MAE comparisons.
- **Alerts**: counts for OPEN, ACKNOWLEDGED and RESOLVED plus total.
- **Evaluation coverage**: prediction snapshot, evaluated, pending and goal-metric snapshot counts and evaluation rate.
- **Model performance**: per-version sample counts, average Brier Score, Log Loss, expected-goals MAE and Poisson goal Log Loss.

Evaluation rate is `evaluatedSnapshots / predictionSnapshots * 100`; when there are no snapshots it is zero. Goal-metric coverage is reported separately because older snapshots may not contain expected-goals values.

## Operational constraints

- Read-only; no model activation, rollback, monitoring execution, prediction rebuild or alert mutation.
- Data is assembled from existing registry, monitoring, alert and prediction snapshot services.
- No database migration is required.
- Alert counts are scoped to the requested season and provider.
