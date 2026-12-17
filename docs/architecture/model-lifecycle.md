# Model Lifecycle Governance

## Lifecycle states

Each provider has independent model versions in the registry:

- `CHALLENGER`: registered implementation that can be evaluated for promotion.
- `CHAMPION`: currently active implementation for that provider.
- `RETIRED`: previously active implementation that remains available for a controlled rollback.

The registry permits only one active Champion per provider. Promotion and rollback lock all registry entries for the provider in a stable order before changing lifecycle state.

## Promotion readiness

Promotion readiness is a read-only assessment. It does not change registry state, activate a strategy or write activation history.

A Challenger is ready only when all conditions hold:

1. The version is registered as a Challenger.
2. Its analytics strategy implementation is available in the application.
3. The requested season has enough common evaluated matches for a fair comparison across model versions.
4. The Challenger ranks first for multiclass Brier Score and Log Loss.
5. The Challenger ranks first for expected-goals MAE and Poisson goal Log Loss, with the configured minimum sample available for those metrics.

Ranks are computed by the existing model comparison use case on the intersection of matches evaluated for every compared model version. Tied first-place ranks are reported as rank 1; the assessment includes all blocking reasons rather than silently selecting a model.

### Readiness API

`GET /api/v1/model-registry/{provider}/challengers/{modelVersion}/readiness?seasonId={seasonId}&minimumSampleSize=30`

The response includes the current Champion version, common sample size, Challenger metric ranks, readiness flag and a list of blockers. This endpoint is safe to call repeatedly and has no lifecycle side effects.

### Promotion API

`POST /api/v1/model-registry/{provider}/challengers/{modelVersion}/promote?seasonId={seasonId}&minimumSampleSize=30`

Requires `X-Ingestion-Admin-Key`. Promotion re-evaluates readiness while holding the provider registry lock. If any criterion is no longer satisfied, the transaction is rejected and no activation history is written. A successful promotion retires the previous Champion, activates the Challenger and writes an immutable activation-history record.

### Rollback API

`POST /api/v1/model-registry/{provider}/rollback`

Requires `X-Ingestion-Admin-Key`. Rollback requires the caller to provide the expected current Champion version, preventing a stale operator request from replacing a newer activation. Only a retired version with an available strategy can be restored. The previous Champion is retired and the rollback is recorded as an immutable activation-history event.

## Operational guidance

- Use readiness assessment before submitting a promotion request.
- Treat a blocked result as an explanation of missing evidence, not as an automatic recommendation to activate a different version.
- Keep the evaluation sample and model versions comparable; do not combine metrics from different seasons or providers.
- Review activation history after every promotion or rollback.
- Degradation monitoring is an observation mechanism; rollback remains an explicit, audited operation.
