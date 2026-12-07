# MVP-13 – Goal Model Evaluation

## Purpose

Extend immutable pre-match prediction evaluation with goal-distribution quality metrics. Evaluation only uses prediction snapshots captured before kickoff.

## Captured data

Each prediction snapshot stores predicted home and away expected goals. Existing snapshots remain valid with null expected-goals fields and continue contributing to outcome-probability metrics.

## Evaluation metrics

- Multiclass Brier score and log loss for home/draw/away probabilities.
- Mean absolute goal error: average absolute difference between predicted expected goals and actual team goals.
- Average Poisson negative log likelihood for each team's observed goal count under the stored expected-goals parameter.
- Existing confidence calibration buckets.

Goal metrics use only snapshots containing both pre-match expected-goals values. Reports expose the number of contributing snapshots to make legacy coverage explicit.

## API

- `GET /api/v1/seasons/{seasonId}/model-evaluation?provider=SOFASCORE`
- `POST /api/v1/seasons/{seasonId}/model-evaluation/rebuild?provider=SOFASCORE`

The report adds `goalMetricSnapshots`, `meanAbsoluteGoalError`, and `averagePoissonGoalLogLoss`.

## Migration

Run `V20261207_03__prediction_goal_evaluation_metrics.sql` manually after backing up the database. Existing prediction rows are not backfilled with invented expected-goals values.
