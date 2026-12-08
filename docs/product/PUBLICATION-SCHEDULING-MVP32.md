# MVP-32 – Publication Scheduling Engine

## Scope

MVP-32 extends the existing publication lifecycle. It does not introduce a parallel delivery subsystem.

- Schedule Telegram delivery for an existing content draft.
- Accept schedules only when the draft is APPROVED and passes the existing readiness evaluation.
- Enforce one publication per draft and channel using the existing unique constraint.
- Treat an identical schedule request as idempotent.
- Cancel an unstarted schedule and allow an explicitly cancelled schedule to be scheduled again.
- Dispatch due schedules through Quartz in bounded batches.
- Reuse the existing publication attempt ledger and delivery-unknown reconciliation.

## API

### Create a schedule

`POST /api/fb/publications/drafts/{draftId}/telegram/schedule`

Request:

```json
{
  "scheduledAt": "2026-12-10T18:00:00Z"
}
```

The timestamp must be in the future. The response contains `status=SCHEDULED` and `scheduledAt`.

### Cancel a schedule

`POST /api/fb/publications/{publicationId}/cancel-schedule`

Only a schedule that has not started can be cancelled. The resulting state is `CANCELLED`.

### Read a publication

`GET /api/fb/publications/{publicationId}`

The response includes `scheduledAt`.

## Quartz configuration

Scheduling is disabled by default. Enable it only after the Telegram channel and bot credentials are configured:

- `APP_SOCIAL_PUBLICATION_SCHEDULER_ENABLED=true`
- `APP_SOCIAL_PUBLICATION_SCHEDULER_CRON=0 * * * * ?`

The default cron checks for due schedules once per minute.

## Safety and delivery semantics

- A non-approved draft cannot be scheduled or published.
- A scheduled publication cannot be sent before its due timestamp, including through the immediate publish endpoint.
- The existing pessimistic publication lock protects attempt creation.
- Quartz uses a persistent job identity and `@DisallowConcurrentExecution`.
- The existing attempt ledger records each actual send.
- An uncertain delivery remains `DELIVERY_UNKNOWN` and is never automatically retried.
- A definitive delivery failure remains visible as `FAILED`; no automatic retry is introduced in this MVP.
- Cancellation is available only before the first delivery attempt.

## Persistence

The `scheduled_at` column is added to the existing `publications` table. The project currently uses Hibernate `ddl-auto=update`; no new parallel table is introduced.
