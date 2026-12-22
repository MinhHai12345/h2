# Multi-platform Publication Architecture

## Scope

This module provides platform-neutral publication identity, dispatch, delivery state tracking and operational reconciliation. The legacy Telegram publishing API remains available. Provider identities are stored as `provider_platform` and `provider_post_id`; legacy Telegram message ID columns are retained for compatibility.

## Channel adapters and capability discovery

- **Telegram:** Bot API `sendMessage`; supports numeric chat ids and public channel usernames. The adapter validates the destination and enforces the Bot API text limit before sending.
- **Facebook Page:** Graph API Page Feed text publishing through `/{page-id}/feed`. Configure a Page access token and supported Graph API version. The person behind the token needs the Page CREATE_CONTENT task (or equivalent management task), with `pages_manage_posts`, `pages_read_engagement` and `pages_show_list` permissions as required by Meta.
- **YouTube:** deliberately gated. YouTube Data API `videos.insert` requires OAuth authorization and a video media asset; a text-only draft is not treated as a successful upload. The media upload pipeline is not implemented by this change.
- **TikTok:** deliberately gated. Content Posting API direct publishing requires approved scopes/app review, creator authorization, creator-info/consent handling and a valid media source. A preview or text-only draft is never reported as delivered.

The capability endpoint reports the adapters currently configured by the application:

```http
GET /api/fb/publications/channels/capabilities
```

A `true` value means the adapter is configured for its current supported capability; it does not mean that every media format is supported. YouTube and TikTok remain unavailable until their complete media and authorization workflows are implemented. Setting credentials alone does not enable a false-positive publication.

## API

- `POST /api/fb/publications/channels/TELEGRAM/drafts/{draftId}`
- `POST /api/fb/publications/channels/FACEBOOK/drafts/{draftId}`
- Request: `{ "destination": "<chat-id-or-page-id>" }`
- `POST /api/fb/publications/{publicationId}/reconciliation/delivered`
- `POST /api/fb/publications/{publicationId}/reconciliation/not-delivered`

Only approved, readiness-validated drafts can be dispatched. A publication is idempotent per draft and channel identity. Telegram retains its legacy destination identity; other providers are namespaced by platform to avoid cross-provider collisions.

## Channel formatting

- Telegram and Facebook receive title plus body.
- YouTube and TikTok receive a concise title only until their media workflows are available.
- Telegram text is checked against the Bot API 4096-character limit before an attempt is created. The application rejects oversized content rather than silently truncating an editorial draft.
- Formatting and validation run before transitioning a publication to SENDING, so local validation errors cannot strand a publication in an in-flight state.

## Delivery semantics and retry safety

- Provider success with an external post id => `PUBLISHED`.
- Definitive provider rejection or unsupported capability => `FAILED`.
- Transport timeout or ambiguous provider response => `DELIVERY_UNKNOWN`; automatic resend is blocked until an operator reconciles provider state.
- The retry policy uses bounded exponential backoff and permits only definitive HTTP 408/429 responses to be retried. Authentication, permission and validation failures are not retried.
- Provider `Retry-After` (Facebook response header) and Telegram `parameters.retry_after` hints are respected, capped by the configured maximum delay.
- Unknown delivery outcomes are never automatically resent. A reconciliation action must confirm either the external post identity or non-delivery before a new attempt can begin.
- Each attempt records provider platform, external post identity where available, HTTP status, bounded error code and response summary.

Quartz processes due retries in bounded batches. The publication row is locked before a new attempt is created, preventing concurrent workers from dispatching the same publication attempt.

## Database

Apply `V20261222_04__multi_platform_publication_identity.sql` after existing manual publication/content migrations. Flyway is disabled in the current application configuration; apply the SQL once, after taking a backup and verifying the existing schema. The migration backfills provider identity from existing Telegram message IDs and adds indexes for provider lookup and due retries.

## Operational configuration

- `app.social.telegram.bot-token` / `TELEGRAM_BOT_TOKEN`
- `app.social.telegram.channel-id` / `TELEGRAM_CHANNEL_ID`
- `app.social.facebook.page-access-token` / `APP_SOCIAL_FACEBOOK_PAGE_ACCESS_TOKEN`
- `app.social.facebook.graph-version` / `APP_SOCIAL_FACEBOOK_GRAPH_VERSION` (default `v27.0`)
- `app.social.publication.retry.maximum-attempts` (default `4`)
- `app.social.publication.retry.initial-delay-seconds` (default `30`)
- `app.social.publication.retry.maximum-delay-seconds` (default `1800`)
- `app.social.youtube.*` and `app.social.tiktok.*` are capability gates only; media upload/direct publishing pipelines are not included.

All `/api/fb/publications/**` endpoints require the `X-Publication-Admin-Key` header. Configure `PUBLICATION_ADMIN_API_KEY`; when it is absent, the publication API returns HTTP 503 instead of running unprotected. Never log provider tokens or the administrative key; store and rotate them through deployment secrets. Restrict provider tokens to the minimum required scopes.

## Provider references

- Meta Page Feed: https://developers.facebook.com/docs/graph-api/reference/page/feed/
- YouTube Data API `videos.insert`: https://developers.google.com/youtube/v3/docs/videos/insert
- TikTok Content Posting API: https://developers.tiktok.com/docs/en/content-posting-api-overview/
