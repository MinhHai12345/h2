# Historical Match Statistics Backfill

## Purpose

Backfill missing SofaScore match statistics for finished matches in a canonical season after reviewing the season coverage report. The operation is bounded, repeatable and isolated per match.

## Preview

The endpoint defaults to a dry run:

`POST /api/v1/seasons/{seasonId}/match-statistics/backfill?provider=SOFASCORE&dryRun=true&limit=200`

It lists eligible matches missing home and/or away expected goals, resolves each canonical match to its SofaScore event identity, and reports candidates that cannot be mapped. It does not call SofaScore or write data.

## Execute

After reviewing the preview, execute the same request with `dryRun=false` and the `X-Ingestion-Admin-Key` header.

- Provider is currently restricted to `SOFASCORE`.
- Batch size must be between 1 and 500; default is 200.
- Only matches identified by the coverage report as missing expected goals are selected.
- Only the match-statistics provider endpoint is called. Match records, lineups, incidents, player statistics and analytics are not changed.
- Each match is isolated. A failed provider request does not stop other matches.
- The existing canonical statistic replacement remains idempotent under the unique match/provider/period/key constraint.
- If the provider returns an empty statistics payload, existing persisted statistics are preserved rather than deleted.
- The response includes per-match outcomes and a fresh coverage report after execution.

## Operational sequence

1. Run the season coverage endpoint.
2. Run backfill with `dryRun=true`.
3. Review missing identities and selected match count.
4. Run backfill with `dryRun=false`.
5. Run coverage again to verify remaining gaps.
6. Run the season pre-match analytics refresh separately when historical data is ready.

The endpoint never triggers analytics automatically.
