# MVP-18 – Model Monitoring & Degradation Detection

## Purpose

Provide a read-only operational signal when the active Champion's observed prediction quality deteriorates on completed matches. Monitoring never changes the registry or recalculates analytics.

## Endpoint

`GET /api/v1/seasons/{seasonId}/model-monitoring?provider=SOFASCORE&windowSize=20&thresholdPercent=25`

## Window selection

- Uses the currently registered Champion for the requested provider.
- For each match, selects the latest snapshot for that Champion by `computedAt`; if that latest snapshot is not evaluated, the match is excluded rather than falling back to an older evaluated snapshot.
- Sorts evaluated samples by kickoff time and compares the most recent N matches with the immediately preceding N matches.
- Requires two complete windows. Otherwise returns `INSUFFICIENT_DATA`.
- Window size is 2–500; threshold is 0–500 percent.

## Metrics and statuses

- Brier Score: compares mean multiclass Brier Score between windows.
- Expected-goals MAE: compares home and away absolute goal errors when both team errors are present. If either window has no complete goal-error observations, this metric is omitted.
- A metric is degraded only when the recent average increases by more than the configured percentage. If the baseline average is zero, any positive recent average is degradation.
- Statuses: `NO_CHAMPION`, `INSUFFICIENT_DATA`, `HEALTHY`, `DEGRADATION_DETECTED`.

## Safety and interpretation

- Read-only endpoint; it does not mutate registry entries, activation history, prediction snapshots, or analytics.
- No automatic rollback, promotion, notifications, or historical recalculation.
- A monitoring signal is not proof of causal model deterioration. Match distribution and sample variance can affect metrics; review the underlying evaluation samples before activation changes.
