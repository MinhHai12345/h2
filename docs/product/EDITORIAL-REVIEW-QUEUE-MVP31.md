# MVP-31 — Editorial Review Queue

## Goal

Expose a focused queue for human review of generated content drafts. Reuse the existing draft lifecycle and persisted evidence; do not introduce a parallel workflow or persistence model.

## API

`GET /api/fb/content/drafts/review-queue?limit=20`

- Returns drafts in `NEEDS_REVIEW` state only.
- Oldest submitted drafts appear first.
- `limit` defaults to 20 and is constrained to 1–100.
- Each item includes the existing draft response, evidence-backed quality report, and publication readiness result.

## Existing review actions

- `POST /api/fb/content/drafts/{draftId}/submit-review`
- `POST /api/fb/content/drafts/{draftId}/approve`
- `POST /api/fb/content/drafts/{draftId}/reject`

Approval continues to require the quality service to pass. Publication readiness remains a separate gate and is evaluated for visibility in the queue.

## Architecture

Controller -> ContentDraftApplicationService -> ContentDraftRepository. The controller composes quality/readiness diagnostics for each queue item. The repository fetch uses an EntityGraph for match, league, teams, analytics and evidence to avoid N+1 reads.

No schema migration, new entity, publication side effect, scheduling, or automatic approval.
