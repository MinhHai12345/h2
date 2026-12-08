# MVP-30 — Multi-format Content Generator

## Goal

Create platform-specific editorial previews from an existing evidence-backed ContentDraft. Keep one approved source of truth and avoid duplicating analytics or introducing a second content persistence lifecycle.

## API

`GET /api/fb/content/drafts/{draftId}/formats`

Returns five deterministic variants:

- `FACEBOOK_POST`: editorial title, complete source analysis, context note and discussion prompt.
- `TELEGRAM_BRIEF`: compact channel-oriented wrapper around the complete source analysis.
- `SHORT_VIDEO_SCRIPT`: hook, evidence section and closing segment.
- `INSTAGRAM_CAROUSEL`: source paragraphs separated into ordered slides.
- `INFOGRAPHIC_BRIEF`: title and exact persisted evidence labels/values.

## Evidence and quality safeguards

- Resolve the existing draft through ContentDraftApplicationService.
- Require ContentDraftQualityService to pass before formatting.
- Reject blocked-insufficient-data and rejected drafts.
- Keep the source analysis intact in long-form and video formats; do not calculate or infer new statistics.
- Infographic values come directly from ContentDraftEvidence.
- Variants are previews only. They are not persisted, approved, scheduled, or published.

## Architecture

Controller -> ContentFormatApplicationService -> existing ContentDraftApplicationService and ContentDraftQualityService. No repository or entity changes, no schema migration, no provider calls and no LLM dependency.

## Follow-up

A later iteration can add configurable platform limits, editorial tone profiles, media asset generation and persistence after the editorial workflow is proven.
