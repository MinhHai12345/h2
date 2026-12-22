# Analytics model governance

## Independent promotion approval

The promotion workflow separates request, review and execution:

1. A requester submits a registered challenger, season, minimum sample and mandatory rationale.
2. A different operator approves or rejects the request with a mandatory review rationale.
3. Execution re-runs the existing evaluation comparison and all existing Brier Score, Log Loss, goal MAE and Poisson Log Loss eligibility gates.
4. The approval becomes completed only when registry promotion and activation-history persistence succeed in the same transaction.

Promotion requests are pessimistically locked during review and execution. A requester cannot review their own request, and only an approved request can execute. Rejected, completed and requested records cannot be reviewed again.

## API

All write endpoints require X-Analytics-Admin-Key configured through ANALYTICS_ADMIN_API_KEY.

- GET /api/v1/model-governance/promotions
- POST /api/v1/model-governance/promotions
- POST /api/v1/model-governance/promotions/{id}/approve
- POST /api/v1/model-governance/promotions/{id}/reject
- POST /api/v1/model-governance/promotions/{id}/execute

## Database

Apply src/main/resources/db/manual/V20261222_07__analytics_model_governance_approvals.sql before deployment. The repository keeps operational SQL under db/manual and Flyway is disabled in the default configuration.

## Identity limitation

The API key authenticates the integration, not a human operator. Requester and reviewer identifiers are currently supplied by the caller. Multi-operator deployments should derive these identities from an identity-aware gateway.
