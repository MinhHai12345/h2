# Analytics model governance access control

## Scope

State-changing model governance operations require a dedicated analytics administrator
credential. Read-only model registry, evaluation, monitoring, and alert queries retain their
existing access behavior.

Protected operations:

- Register a challenger model.
- Promote a challenger to Champion.
- Roll back to a retired model version.
- Rebuild season model evaluation.
- Acknowledge or resolve a model monitoring alert.

## Configuration

Set a unique, high-entropy `ANALYTICS_ADMIN_API_KEY` in the deployment secret manager.
Do not reuse the ingestion, content, or publication credentials.

Send the credential in the `X-Analytics-Admin-Key` header for protected requests.

## Failure behavior

- Missing server-side key: HTTP 503; state-changing model governance operations are disabled.
- Missing or invalid request key: HTTP 401.
- Successful constant-time key comparison: request continues to the controller.
- Rejected responses include `Cache-Control: no-store`.
- Credentials are never accepted through query parameters or request bodies.

The existing model registry transaction locks, promotion eligibility checks, expected-current-
version rollback guard, and immutable activation history remain in the application service.
This filter is an operator access boundary, not a replacement for those domain invariants.

## Identity and audit

The existing activation history records actor, reason, action, model versions, and evaluation
sample size. Alert state transitions continue to record the supplied operator identity.
Deployments exposed to multiple human operators should place this API behind an identity-aware
gateway and derive actor identity from authenticated claims rather than trusting caller input.
