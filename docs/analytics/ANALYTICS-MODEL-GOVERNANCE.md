# Analytics model governance

## Independent promotion approval

The promotion workflow separates request, review and execution:

1. A requester submits a registered challenger, season, minimum sample and mandatory rationale.
2. A different operator approves or rejects the request with a mandatory review rationale.
3. Execution re-runs the existing evaluation comparison and all existing Brier Score, Log Loss, goal MAE and Poisson Log Loss eligibility gates.
4. The approval becomes completed only when registry promotion and activation-history persistence succeed in the same transaction.

Promotion requests are pessimistically locked during review and execution. A requester cannot review their own request, and only an approved request can execute. Rejected, completed and requested records cannot be reviewed again.

## Immutable model artifacts

Model artifacts are registered once per provider/model version with an artifact URI, SHA-256 checksum, framework/runtime metadata and registering operator. Metadata columns are non-updatable, checksums must be 64 hexadecimal characters, and only registered Challenger versions can receive an artifact. Duplicate artifact registration is rejected. The artifact endpoint is protected by the analytics administration key.

Apply `src/main/resources/db/manual/V20261222_08__analytics_model_artifacts.sql` together with the approval schema.

## API

All write endpoints require X-Analytics-Admin-Key configured through ANALYTICS_ADMIN_API_KEY.

- GET /api/v1/model-governance/artifacts?provider=SOFASCORE
- POST /api/v1/model-governance/artifacts
- GET /api/v1/model-governance/promotions
- POST /api/v1/model-governance/promotions
- POST /api/v1/model-governance/promotions/{id}/approve
- POST /api/v1/model-governance/promotions/{id}/reject
- POST /api/v1/model-governance/promotions/{id}/execute

## Database

Apply src/main/resources/db/manual/V20261222_07__analytics_model_governance_approvals.sql before deployment. The repository keeps operational SQL under db/manual and Flyway is disabled in the default configuration.

The former direct promotion endpoint under `/api/v1/model-registry/{provider}/challengers/{version}/promote` has been removed so it cannot bypass the approval workflow.

## Identity limitation

The API key authenticates the integration, not a human operator. Requester and reviewer identifiers are currently supplied by the caller. Multi-operator deployments should derive these identities from an identity-aware gateway.
