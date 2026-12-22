# Model Evaluation

## Prediction snapshots

Each READY Match Analytics calculation completed strictly before kickoff is recorded as an immutable prediction snapshot. A new calculation creates a new snapshot; an identical match/provider/model-version/computation-time tuple is idempotent.

The snapshot preserves the original home/draw/away probabilities. Rebuilding Match Analytics never overwrites an earlier snapshot. Snapshots with a computation time at or after kickoff, or with INSUFFICIENT_DATA status, are not recorded.

## Evaluation metrics

- **Multiclass Brier Score:** sum of squared errors across HOME, DRAW and AWAY. The score ranges from 0 to 2; lower is better.
- **Log Loss:** negative natural logarithm of the probability assigned to the actual outcome. A floor of 1e-15 prevents an infinite result when the model assigns zero probability.
- **Calibration:** snapshots are grouped into ten buckets by maximum predicted outcome probability. Each bucket reports average confidence, observed accuracy, sample count and a two-sided 95% Wilson score confidence interval for observed accuracy. The interval is intentionally retained for small buckets (rather than relying on a normal approximation); a wide interval signals that the bucket's observed accuracy is uncertain.

Reports are grouped by model version. Results from different model versions must not be combined into a single aggregate. Calibration is descriptive and should be interpreted with sample size in mind.

## Evaluation rules

- Only FINISHED matches with both final scores are evaluated.
- Unfinished matches remain pending.
- Re-running evaluation is idempotent for an unchanged final score.
- If an authoritative final score is corrected, the stored outcome and metrics are recalculated from the same immutable probability snapshot.
- All timestamps use the application's UTC clock.

## API

- GET /api/v1/seasons/{seasonId}/model-evaluation?provider=SOFASCORE
- POST /api/v1/seasons/{seasonId}/model-evaluation/rebuild?provider=SOFASCORE (requires X-Ingestion-Admin-Key)

The rebuild operation evaluates every eligible pending or score-corrected snapshot in the requested season and provider.


## Rolling performance monitoring

The monitoring endpoint compares two consecutive chronological windows for each model version. Within each model version, only the latest evaluated snapshot per match is used; snapshots are ordered by match kickoff time.

- **Baseline window:** the window immediately before the latest window.
- **Current window:** the most recent completed window.
- **Expected Calibration Error (ECE):** weighted absolute difference between average confidence and observed accuracy across the same ten confidence buckets.
- **Relative metric change:** (current metric − baseline metric) / baseline metric. Positive values indicate degradation for Brier Score and Log Loss.
- **Status:** `DEGRADING` when either outcome metric exceeds the configured relative degradation threshold; `IMPROVING` when both improve beyond it; otherwise `STABLE`. If either window is below the minimum sample size, status is `INSUFFICIENT_DATA`.

The endpoint never combines different model versions. It reports each version independently and does not automatically promote, retire or modify a model.

## Monitoring API

`GET /api/v1/seasons/{seasonId}/model-evaluation/monitoring`

Query parameters:

- `provider`: defaults to `SOFASCORE`.
- `windowSize`: number of matches per window; defaults to 20 and is limited to 2–500.
- `minimumSampleSize`: minimum observations required in each window; defaults to 10 and must be between 2 and `windowSize`.
- `degradationThreshold`: relative change threshold; defaults to 0.20 (20%) and must be between 0 and 1.

Example:

`GET /api/v1/seasons/5/model-evaluation/monitoring?provider=SOFASCORE&windowSize=20&minimumSampleSize=10&degradationThreshold=0.20`

The response includes baseline/current sample counts, Brier Score, Log Loss, relative changes and ECE for each model version. An insufficient-data response contains null metric values instead of drawing a conclusion from an undersized sample.
