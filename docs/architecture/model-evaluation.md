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

## Chronological temporal backtesting

Temporal backtesting evaluates each model version on an earlier training period and a strictly later holdout period. It does not fit or modify a model; it measures the quality of the already-recorded pre-match predictions without allowing later matches to influence the earlier period.

- Only evaluated snapshots with a non-null match kickoff are considered.
- Any snapshot computed at or after kickoff is excluded and counted as a temporal-leakage exclusion.
- When multiple eligible snapshots exist for the same match and model version, only the latest pre-match snapshot is retained.
- Matches are ordered by kickoff time. The configured training ratio determines the chronological cutoff; every holdout match is later than the training period.
- Brier Score, Log Loss and ECE are reported independently for training and holdout periods.
- A model is marked `ELIGIBLE` only when both periods meet the minimum sample size. Otherwise, metric comparisons are withheld and status is `INSUFFICIENT_DATA`.

The report is diagnostic. It does not automatically select or promote a model; selection governance must consider the holdout metrics, sample sizes, calibration uncertainty and other operational constraints.

## Temporal backtesting API

`GET /api/v1/seasons/{seasonId}/model-evaluation/backtesting`

Query parameters:

- `provider`: defaults to `SOFASCORE`.
- `trainingRatio`: chronological training fraction; defaults to `0.70` and must be between 0.50 and 0.90.
- `minimumSampleSize`: minimum observations required in both periods; defaults to 10 and must be between 2 and 10000.

Example:

`GET /api/v1/seasons/5/model-evaluation/backtesting?provider=SOFASCORE&trainingRatio=0.70&minimumSampleSize=10`

The response includes the training cutoff, training/holdout sample sizes, temporal-leakage exclusions, Brier Score, Log Loss and ECE for both periods.


## Probability calibration engine

The calibration engine fits multiclass one-vs-rest calibrators for HOME, DRAW and AWAY. Isotonic Regression uses pool-adjacent-violators monotonic fitting; Platt Scaling fits a regularized-by-bounds logistic transform with deterministic gradient descent. The three calibrated outputs are clipped and normalized to a valid probability simplex.

Calibration is fitted only on the earlier chronological training period. The strictly later holdout period is used only to measure before/after multiclass Brier Score, Log Loss and ECE. The holdout is never passed to the fitting algorithm. At least the configured minimum sample size is required independently in both periods. The calibration operation does not retrain the underlying prediction model.

Each fit creates an immutable, versioned calibration artifact containing the method, serialized parameters, training sample size and temporal cutoff. Artifacts are stored with status `STORED_NOT_ACTIVATED`; this release intentionally does not switch the active model or calibration configuration. Activation remains an explicit governance operation and should be introduced only with runtime prediction-path support and approval controls.

### API

- `POST /api/v1/model-calibration/seasons/{seasonId}/fit?provider=SOFASCORE&modelVersion=v1&method=ISOTONIC&trainingRatio=0.70&minimumSampleSize=30`
- `GET /api/v1/model-calibration/artifacts?provider=SOFASCORE&modelVersion=v1`

Supported methods are `ISOTONIC` and `PLATT`. The fit response reports the training/holdout sample sizes, training cutoff, holdout metrics before/after calibration and the non-activated artifact version.


## Calibration runtime and independent governance

Calibration artifacts remain `STORED_NOT_ACTIVATED` after fitting. Runtime use requires a separate request/review/activation sequence:

1. The requester submits an artifact for approval with an actor and reason.
2. A different reviewer approves or rejects the request with an auditable reason.
3. Only an approved artifact can be activated.
4. Activation locks the provider/model-version artifact scope and retires the previously active calibration artifact atomically.
5. An operator can roll back to a retired artifact independently of the model registry Champion. Rollback records its actor and reason.

At most one artifact is selected as active for a provider/model-version scope. The runtime resolver reads only an `ACTIVE` artifact. If no active artifact exists, original model probabilities are preserved. An invalid active artifact fails the analytics operation rather than silently producing uncalibrated output.

The active calibration is applied to HOME/DRAW/AWAY probabilities after the underlying analytics strategy calculates its output. Expected goals, over-2.5 probability, both-teams-score probability and Match Attractiveness Index are not modified by this multiclass calibrator. The resulting `calibrationVersion` is stored on `match_analytics` and copied into the immutable `match_prediction_snapshots`, allowing evaluation and monitoring to distinguish model version from calibration version.

### Governance API

- `POST /api/v1/model-calibration/artifacts/{id}/request-approval`
- `POST /api/v1/model-calibration/artifacts/{id}/approve`
- `POST /api/v1/model-calibration/artifacts/{id}/reject`
- `POST /api/v1/model-calibration/artifacts/{id}/activate`
- `POST /api/v1/model-calibration/artifacts/{id}/rollback`
- `GET /api/v1/model-calibration/artifacts?provider=SOFASCORE&modelVersion=v1`

Approval and rollback bodies use `actor` and `reason`. The requester cannot approve their own artifact. Calibration activation and rollback do not promote, retire or roll back a model registry entry.

### Calibration quality monitoring

`GET /api/v1/model-calibration/seasons/{seasonId}/monitoring?provider=SOFASCORE&minimumSampleSize=20`

The monitoring report groups evaluated prediction snapshots by the exact calibration version that produced them. It reports sample size, Brier Score, Log Loss and ECE. Metrics are withheld until the configured minimum sample size is reached. This is version-attributed monitoring; it does not automatically activate, retire or roll back a calibration artifact.
