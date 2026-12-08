# MVP-36 — Publication Performance Trends

## Goal

Expose daily publication trends for a bounded reporting window, including an overall daily series and separate daily series for each channel.

## API

`GET /api/fb/publications/operations/trends?from={ISO-8601}&to={ISO-8601}`

- Both timestamps are required.
- The range is half-open: `from <= createdAt < to`.
- Maximum range: 93 days.
- Dates are grouped using the database date of `created_at`.

## Metrics

Each daily point includes total publications, counts by lifecycle status, and summed attempt count. The report includes:

- `daily`: daily totals across all channels.
- `channels`: one daily series per channel.

`DELIVERY_UNKNOWN` remains separate from confirmed failures. The report describes the creation-time cohort, not delivery-completion dates.

## Architecture

- Repository: native grouped SQL aggregate by date, channel, and status; does not load entities.
- Application: validates range and builds immutable daily and per-channel series.
- API: read-only trends endpoint.
- No schema migration or publication lifecycle changes.

## Regression repair

The CI run for MVP-35 exposed a missing Spring Data repository method used by `PublicationStateService.findDueScheduled`. This change restores `findAllByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc` with a bounded pageable query, so scheduled publication processing compiles again.

## Tests

Unit tests cover daily aggregation, channel separation, empty results, and date-range validation.
