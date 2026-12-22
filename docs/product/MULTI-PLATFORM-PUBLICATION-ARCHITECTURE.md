# Multi-platform Publication Architecture

## Scope
This change adds a platform-neutral publication adapter contract while preserving the existing Telegram publisher API. Publication and attempt records now store provider-neutral external post identity (provider_platform, provider_post_id); legacy Telegram message id columns remain for compatibility.

## Channel adapters
- **Telegram:** Bot API sendMessage, using a configured bot token and the destination supplied to the publication request.
- **Facebook Page:** Graph API Page feed publishing through /{page-id}/feed. Configure a Page access token and a supported Graph API version. The person behind the token needs the Page CREATE_CONTENT task (or equivalent management task), with pages_manage_posts, pages_read_engagement and pages_show_list permissions as required by Meta.
- **YouTube:** deliberately gated. YouTube Data API videos.insert requires OAuth authorization and a video media asset; a text-only draft is not treated as a successful upload. A media upload pipeline is not implemented by this change.
- **TikTok:** deliberately gated. Content Posting API direct publishing requires approved scopes/app review, creator authorization and a valid media source. A preview or text-only draft is never reported as delivered.

The adapter registry exposes configured capabilities. YouTube/TikTok remain unavailable until their complete media and authorization pipelines are implemented; setting credentials alone does not enable a false-positive publication.

## API
- POST /api/fb/publications/channels/TELEGRAM/drafts/{draftId}
- POST /api/fb/publications/channels/FACEBOOK/drafts/{draftId}
- Request: { "destination": "<chat-id-or-page-id>" }
- POST /api/fb/publications/{publicationId}/reconciliation/delivered
- POST /api/fb/publications/{publicationId}/reconciliation/not-delivered

Only approved, readiness-validated drafts can be dispatched. A publication is idempotent per draft and destination. The provider platform and external post id are persisted on definitive success.

## Delivery semantics and retry safety
- Provider success with an external post id => PUBLISHED.
- Definitive provider rejection => FAILED.
- Transport timeout or ambiguous provider response => DELIVERY_UNKNOWN; automatic resend is blocked until an operator reconciles the provider state.
- The retry policy uses bounded exponential backoff and permits only definitive rate-limit responses (HTTP 408/429) to be retried. Authentication, permission and validation failures are not retried.
- Reconciliation requires operator identity and a note. A delivered reconciliation records the provider platform and external post id; a not-delivered reconciliation enables a subsequent explicit attempt.

Quartz processes due retries in bounded batches. Only definitive HTTP 408/429 responses are scheduled with exponential backoff; unknown delivery outcomes are never automatically resent.

## Database
Apply V20261222_04__multi_platform_publication_identity.sql after existing manual publication/content migrations. Manual DDL is used because Flyway is disabled in the current application configuration. The migration is one-time and should be applied once after backup/validation.

## Operational configuration
- app.social.telegram.bot-token / TELEGRAM_BOT_TOKEN
- app.social.facebook.page-access-token / APP_SOCIAL_FACEBOOK_PAGE_ACCESS_TOKEN
- app.social.facebook.graph-version / APP_SOCIAL_FACEBOOK_GRAPH_VERSION (default v27.0)
- app.social.youtube.* and app.social.tiktok.* are readiness gates only; the media upload/direct publishing pipelines are not included.

Protect publication and reconciliation endpoints with deployment-level authentication/authorization before exposing them publicly. Never log provider access tokens.
