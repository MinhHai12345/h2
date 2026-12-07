# Publication Operations MVP

## Purpose

Provide an operational read model for Telegram publication without coupling publication state management to controllers or the Quartz operations module.

## Endpoints

- `GET /api/fb/publications/operations/summary`: counts by publication state, outcomes in the last 24 hours, and terminal success rate.
- `GET /api/fb/publications/operations?status=DELIVERY_UNKNOWN&page=0&size=20`: paginated publication history. The status filter is optional; page size is limited to 100.
- `GET /api/fb/publications/operations/attention`: publications in `DELIVERY_UNKNOWN` and publications still in `SENDING` beyond the configured threshold.

## Metrics

The terminal success rate is calculated as:

`PUBLISHED / (PUBLISHED + FAILED) * 100`

Only definitive terminal outcomes are included. `PENDING`, `SENDING`, and `DELIVERY_UNKNOWN` are excluded so uncertain delivery is not misrepresented as a success or failure.

Recent published outcomes use `publishedAt`; recent failed outcomes use `updatedAt`. Both use a rolling 24-hour UTC window from the application clock.

## Stale delivery detection

The default stale `SENDING` threshold is 15 minutes and can be changed with:

`app.publication.operations.stale-sending-minutes`

Allowed values are 1 to 1440 minutes. A stale `SENDING` publication is a reconciliation candidate, not permission to resend. Operators must confirm the Telegram channel outcome and use the existing reconciliation endpoints. The operations API never triggers a resend or mutates publication state.

## Operational safeguards

- Read-only endpoints; no side effects.
- Stable pagination and a bounded page size.
- `DELIVERY_UNKNOWN` remains a distinct state.
- Stale `SENDING` is surfaced separately from explicit unknown delivery.
- No bot token, request authorization header, or message body is exposed in the operations read model.
