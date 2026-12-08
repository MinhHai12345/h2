# MVP-43 — Strategy-aware Content Draft Generation

## Objective
Use the currently active editorial strategy profile as internal guidance when generating a new match draft, while keeping publishable copy separate from editorial instructions.

## Behavior
- Resolve the active profile once per generation request.
- Store the active profile database identity in `content_drafts.strategy_profile_version`.
- Store up to three qualified pillar actions in `content_drafts.strategy_guidance`.
- Expose both fields in the draft API response for the editorial workflow.
- Do not append internal guidance to the publishable `body`.
- If no active profile exists or the profile has insufficient evidence, draft generation continues normally with no guidance.
- Include the strategy profile version in the idempotency decision: a changed active profile creates a new draft revision even when the analytics snapshot has not changed.
- Existing drafts remain unchanged, preserving review history and the exact strategy version used at creation.

## API impact
Existing `POST /api/fb/content/drafts` and draft read endpoints remain compatible, with two additional response fields:
- `strategyProfileVersion`
- `strategyGuidance`

## Guardrails
- Strategy guidance is editorial metadata, not publication copy.
- No automatic activation or modification of strategy profiles.
- No changes to approval, rejection, or publication lifecycle.
- The active profile is read-only from the content generation flow.
- Insufficient evidence never creates a qualified editorial recommendation.

## Validation
Unit tests cover:
- applying qualified strategy guidance and persisting the profile version;
- keeping editorial guidance separate from the publishable body;
- creating a new draft revision when the active strategy profile changes.
