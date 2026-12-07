# MVP-22 – Analytics Data Quality Remediation Workflow

## Endpoint

`POST /api/v1/seasons/{seasonId}/analytics-data-quality/remediate?provider=SOFASCORE&dryRun=true&limit=200`

Requires the existing `X-Ingestion-Admin-Key` configured through `app.ingestion.operations.api-key`. The endpoint fails closed when the key is not configured.

## Workflow

1. Reassess missing expected-goals observations using the existing season statistics coverage service.
2. Reuse the existing historical statistics backfill application service to resolve SofaScore event identities and preview or synchronize missing statistics.
3. Identify future `NOT_STARTED` fixtures without analytics or with `INSUFFICIENT_DATA` analytics.
4. In execution mode, rebuild only those non-READY analytics snapshots through the existing match analytics application service.
5. Return per-match outcomes, before/after expected-goals coverage and finished matches with missing scores.

## Safety and idempotency

- `dryRun=true` by default. Preview resolves provider identities but does not fetch statistics or rebuild analytics.
- Execution is explicitly requested with `dryRun=false`.
- Existing statistics backfill behavior is reused; it preserves prior observations when the provider returns an empty response.
- READY future analytics snapshots are not rebuilt, avoiding unnecessary recomputation and new content revisions.
- A failed match does not prevent processing the remaining candidates.
- Batch limit is 1–500 and applies independently to statistics and analytics candidates.
- Finished matches missing scores are reported but never modified by this workflow.
- Only SOFASCORE is supported in this MVP.

## Non-goals

No automatic scheduling, provider-wide match sync, score correction, model promotion/rollback, or content publication is performed.
