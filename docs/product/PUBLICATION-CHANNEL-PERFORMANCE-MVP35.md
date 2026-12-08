# MVP-35 — Publication Channel Performance Analytics

## Goal

Provide a read-only, date-bounded report of publication activity grouped by destination channel. The report supports operational evaluation without changing publication delivery or persistence behavior.

## API

`GET /api/fb/publications/operations/channel-performance?from={ISO-8601}&to={ISO-8601}`

- Both timestamps are required and interpreted as instants.
- The range is half-open: `from <= createdAt < to`.
- The maximum range is 93 days.
- Results are grouped by channel and ordered by published count descending, then channel ID ascending.

## Metrics

Each channel reports total publications and counts by lifecycle status: pending, scheduled, sending, published, failed, cancelled, and delivery unknown.

- Terminal success rate = published / (published + failed) × 100.
- `DELIVERY_UNKNOWN` is intentionally excluded from the terminal success-rate denominator because delivery has not been confirmed.
- Average attempts per publication = sum(attemptCount) / total publications in the selected creation-time cohort.
- Rates are rounded to one decimal place; average attempts are rounded to two decimal places.
- A channel with no terminal outcomes has a success rate of 0.0%.

## Architecture

- Repository: one grouped JPQL aggregate query; no publication entities are loaded.
- Application: validates the requested range and calculates channel-level metrics.
- API: exposes the read-only report endpoint.
- No schema migration or new table is required.

## Validation

Unit tests cover aggregation, status separation, terminal success-rate calculation, zero-denominator behavior, average attempts, and date-range validation.
