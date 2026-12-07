# Model Rollback & Activation History

## Scope
- Every successful model promotion and rollback writes an append-only activation history row.
- Rollback restores a previously retired model implementation for future analytics rebuilds only.
- The current Champion is retired and the selected retired version becomes Champion in one transaction.
- Provider registry rows are pessimistically locked before state changes.
- A rollback requires the caller to provide the expected current Champion to prevent stale operator actions.
- The target strategy implementation must already be deployed.
- No historical MatchAnalytics or prediction snapshot is rewritten.

## API
- `GET /api/v1/model-registry/{provider}/activation-history`
- `POST /api/v1/model-registry/{provider}/rollback`

Rollback request body:
```json
{
  "targetModelVersion": "poisson-ema-player-impact-readiness-v3",
  "expectedCurrentModelVersion": "poisson-candidate-v4",
  "actor": "analytics-operator",
  "reason": "Observed degradation in the latest evaluation window"
}
```

All mutations require `X-Ingestion-Admin-Key`. Promotion accepts optional `actor` and `reason` query parameters; defaults are recorded explicitly when omitted.

## Operational notes
- Apply manual migration `V20261207_05__model_activation_history.sql` before deploying.
- History rows have no update/delete application operations.
- This records the supplied operator identity; it is not an authenticated principal. Replace with the authenticated identity when an authorization principal is introduced.
- Rollback is an operational action, not a model quality evaluation and does not trigger a data rebuild.
