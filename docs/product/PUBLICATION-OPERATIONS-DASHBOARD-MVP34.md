# Publication Operations Dashboard — MVP-34

## API
`GET /api/fb/publications/operations/dashboard`

Returns a single read-only snapshot containing:
- Existing publication totals and 24-hour outcome metrics.
- Attention queues for stale SENDING and DELIVERY_UNKNOWN publications.
- Scheduled, cancelled and published calendar events in the next seven days.
- UTC daily activity totals split into scheduled, published and cancelled counts.

## Implementation
- Aggregation is in PublicationOperationsService.
- Existing repository queries and calendar query are reused.
- Controller maps the application snapshot into an API response.
- No new persistence model, table, or migration is required.
- The seven-day event query retains the existing 500-event safety cap.

## Verification
Unit coverage verifies the dashboard window, upcoming event list and daily scheduled aggregation.
