# Publication Calendar — MVP-33

## Goal
Expose a bounded calendar view over existing publication records so editorial operators can inspect upcoming scheduled content, cancelled slots, and completed publication events without introducing a separate calendar persistence model.

## API
`GET /api/fb/publications/operations/calendar?from=2026-12-01T00:00:00Z&to=2026-12-31T00:00:00Z`

- `from` is inclusive and `to` is exclusive; both are ISO-8601 instants.
- Maximum query window: 93 days.
- Maximum returned events: 500.
- Includes `SCHEDULED` and `CANCELLED` items by `scheduledAt`, and `PUBLISHED` items by `publishedAt`.
- Events are ordered chronologically and expose publication/draft IDs, channel, status, event time, scheduled time, published time, and attempt count.

## Design
- Reuses the existing Publication entity and repository; no new table or migration.
- Query and range validation live in the application service.
- Controller only maps the response.
- Uses a fixed upper bound to prevent unbounded calendar reads.

## Verification
- Unit tests cover a valid calendar window and invalid/overlong ranges.
- Existing publication operations and lifecycle tests remain part of the Maven test suite.
