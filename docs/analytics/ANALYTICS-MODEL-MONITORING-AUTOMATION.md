# Analytics model monitoring automation

## Automatic rollback

Automatic rollback is opt-in and disabled by default:

- `APP_ANALYTICS_MODEL_AUTO_ROLLBACK_ENABLED=false`
- `APP_ANALYTICS_MODEL_AUTO_ROLLBACK_CONSECUTIVE_RUNS=3`

When enabled, a rollback is considered only after the configured number of consecutive monitoring runs report degradation for the same Champion version. The previous version must be available in the immediately preceding PROMOTE activation record. The registry rollback method then takes the provider-wide pessimistic lock, verifies the expected current Champion, verifies the target is RETIRED, resolves the target strategy and writes a ROLLBACK activation history row.

The feature deliberately does not select an arbitrary retired version. It does not roll back when there is no previous promotion target, when the activation history is not the latest PROMOTE action, when the Champion changed, or when registry invariants fail. A successful rollback is naturally one-shot because the latest activation action becomes ROLLBACK.

Monitoring currently records runs and alerts through the existing monitoring endpoint. Automatic rollback is evaluated during that same monitoring operation; no additional scheduler or database table is required. Configure a trusted monitoring caller to invoke monitoring at a controlled cadence. Avoid frequent polling because each invocation creates a monitoring run.

## Prediction distribution drift

`GET /api/v1/seasons/{seasonId}/model-monitoring/drift?provider=SOFASCORE`

The report is scoped to the current Champion and compares the most recent prediction window with the immediately preceding baseline window. It measures:

- Mean absolute shift across the home/draw/away probability distributions.
- Relative shift in mean predicted expected goals, when xG snapshots are available.
- Recent mean Brier Score as an accompanying quality signal.

Defaults:

- `APP_ANALYTICS_MODEL_DRIFT_WINDOW_SIZE=20`
- `APP_ANALYTICS_MODEL_DRIFT_THRESHOLD=0.15`

This is prediction-output drift, not raw input-feature drift. The current snapshot schema does not persist a versioned feature vector, so feature-level PSI/KS tests would be misleading until feature snapshots and schema versions are stored.

## Governance dashboard

The existing endpoint `GET /api/v1/seasons/{seasonId}/analytics-operations?provider=SOFASCORE` now includes:

- Registered immutable artifact count.
- Promotion requests by REQUESTED, APPROVED, REJECTED and COMPLETED state.
- Latest model activation history, including promotion/rollback actor and reason.

Existing evaluation coverage, Champion, monitoring and alert summaries remain available.

## Operational safety

- Keep automatic rollback disabled until monitoring cadence, sample volume and model strategy availability have been validated in the target environment.
- Set the consecutive-run threshold to at least 2; values outside 2–20 are rejected at execution time.
- Protect monitoring invocation at the gateway/network layer. The monitoring GET endpoint has historical write behavior (run/alert persistence); do not expose it as an unrestricted public read.
- Requester/reviewer/actor values are currently integration-supplied. For multi-operator audit attribution, derive identity from a trusted identity-aware gateway.
