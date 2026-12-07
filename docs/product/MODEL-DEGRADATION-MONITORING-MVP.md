# Model Degradation Monitoring MVP

## Purpose
Provide a read-only operational signal when the active Champion's observed prediction quality deteriorates on completed matches. The monitor never changes the registry or recalculates analytics.

## Endpoint
`GET /api/v1/seasons/{seasonId}/model-monitoring?provider=SOFASCORE&windowSize=20&thresholdPercent=25`

- Uses the currently registered Champion.
- Selects the latest prediction snapshot per match for that model version; if that latest snapshot is not evaluated, the match is not included.
- Orders evaluated matches by kickoff and compares the most recent N matches with the immediately preceding N matches.
- Detects degradation when average Brier Score or expected-goals MAE increases by more than the configured percentage.
- Expected-goals MAE is evaluated only when both team-level goal errors are available.
- Requires two complete windows. Otherwise returns `INSUFFICIENT_DATA`.
- Returns `NO_CHAMPION` when no Champion is registered.
- Statuses: `NO_CHAMPION`, `INSUFFICIENT_DATA`, `HEALTHY`, `DEGRADATION_DETECTED`.

## Safety and interpretation
- A lower Brier Score and lower expected-goals MAE are better.
- The report is a monitoring signal, not proof of causal model deterioration. Match distribution and sample variance can affect metrics.
- Thresholds are configurable per request and validated.
- No automatic rollback, Champion promotion, notification, or historical snapshot mutation occurs.
- Review the underlying evaluation report and sample before taking an activation action.
