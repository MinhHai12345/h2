# Telegram Publication MVP

## Configuration

Set the following environment variables before enabling Telegram publication:

- `TELEGRAM_BOT_TOKEN`: bot token supplied by BotFather. Keep it in the deployment secret store; never commit it.
- `TELEGRAM_CHANNEL_ID`: target channel username (for example, `@h2_channel`) or numeric chat id.
- `TELEGRAM_TIMEOUT_MILLIS`: request timeout; defaults to 15000.

The bot must have permission to publish messages in the target channel.

## Workflow

1. Generate a match preview and submit it for editorial review.
2. Approve the draft. The publication service re-evaluates readiness immediately before sending.
3. Call `POST /api/fb/publications/drafts/{draftId}/telegram`.
4. Inspect `GET /api/fb/publications/{publicationId}` and `GET /api/fb/publications/{publicationId}/attempts`.

Only one publication row can exist for a given draft and channel. Repeating a request after successful publication returns the existing publication and does not send another message. A known Telegram rejection is recorded as `FAILED`; a later explicit publish request may create another attempt.

## Delivery safety

The system commits publication status `SENDING` and a `STARTED` attempt record before making the HTTP request. This state is committed in a separate database transaction, so a process crash during network delivery does not silently reset the publication to `PENDING`.

A timeout, connection interruption, incomplete success response, or Telegram 5xx response is recorded as `DELIVERY_UNKNOWN`. If the process stops before recording a response, the persisted `SENDING` state and `STARTED` attempt remain available for manual reconciliation. Neither state can be sent again automatically.

Before reconciling a `SENDING` publication, wait until the configured Telegram request timeout has elapsed and verify that no request is still in flight. Then inspect the channel and reconcile the outcome:

- `POST /api/fb/publications/{publicationId}/reconcile/published` with `telegramMessageId`, `operator`, and `note` if the message exists.
- `POST /api/fb/publications/{publicationId}/reconcile/not-delivered` with `operator` and `reason` if the message does not exist. A subsequent explicit publish request can then retry.

Each outbound request has a retained `PublicationAttempt` record. Its state is updated as the request progresses, but records are not deleted. Bot tokens and authorization headers are never persisted in publication records or attempt metadata.

## API examples

```http
POST /api/fb/publications/drafts/123/telegram
```

```http
GET /api/fb/publications/456
GET /api/fb/publications/456/attempts
```

Reconcile as delivered:

```json
{
  "telegramMessageId": 98765,
  "operator": "editor",
  "note": "Đã xác nhận bài viết xuất hiện trên channel"
}
```

Reconcile as not delivered:

```json
{
  "operator": "editor",
  "reason": "Đã kiểm tra channel và xác nhận không có bài viết"
}
```

The current reviewer/operator fields are supplied by the API request because this module does not yet have an authenticated editorial identity contract. They should be replaced by the authenticated principal when that security role is introduced.
