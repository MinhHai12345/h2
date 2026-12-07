# MVP-19 – Model Monitoring History & Alert Management

## Scope
Persist each monitoring execution and maintain one alert identity per season, provider, model version and metric. Alert records retain first/last detection, latest metric values and operator lifecycle metadata.

## API
- `GET /api/v1/seasons/{seasonId}/model-monitoring/history?provider=SOFASCORE` – latest 100 monitoring runs.
- `GET /api/v1/seasons/{seasonId}/model-monitoring/alerts?provider=SOFASCORE` – alerts for the season/provider.
- `POST /api/v1/seasons/{seasonId}/model-monitoring/alerts/{alertId}/acknowledge?actor=...`
- `POST /api/v1/seasons/{seasonId}/model-monitoring/alerts/{alertId}/resolve?actor=...`

Calling the existing monitoring GET now records a monitoring run. Degradation opens or refreshes metric-specific alerts. A resolved alert reopens if that same metric degrades again. Repeated detections do not create duplicate alert rows.

## Lifecycle
OPEN -> ACKNOWLEDGED -> RESOLVED. An alert may reopen to OPEN on a subsequent degradation. Acknowledgement and resolution require an operator identifier.

## Operational constraints
- No automatic Champion change, rollback, prediction rebuild or social notification.
- History is append-only at application level; alert rows are mutable to support lifecycle state.
- Manual SQL migration is required because Flyway is disabled in this repository.
- Mutating alert endpoints must be protected by the deployment's existing API gateway/authentication policy before public exposure.
