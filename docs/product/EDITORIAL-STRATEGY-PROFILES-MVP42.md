# MVP-42 — Versioned Editorial Strategy Profiles

## Objective
Persist a versioned, reviewable strategy context derived from the MVP-41 feedback brief. Content-generation workflows can read the active profile without coupling generation to performance aggregation.

## API
- `POST /api/fb/content/strategy-profiles?from={ISO-8601}&to={ISO-8601}`: generate a new DRAFT profile from the feedback report.
- `POST /api/fb/content/strategy-profiles/{profileId}/activate`: explicitly activate a draft with a reviewer identity.
- `GET /api/fb/content/strategy-profiles/active`: retrieve the current profile and structured strategy context.
- `GET /api/fb/content/strategy-profiles/{profileId}`: retrieve a historical version.

The generated database identity is the immutable profile version. New profiles are always DRAFT.

## Lifecycle
`DRAFT -> ACTIVE -> ARCHIVED`

Activating a new profile archives the previously active profile in the same transaction. Activation requires an explicit reviewer; no background task changes the active strategy.

## Data and guardrails
- Stores the exact feedback report payload and its reporting window/sample threshold.
- Preserves historical profiles for audit and rollback review.
- Keeps insufficient-sample warnings and observational interpretation notes in the payload.
- Does not mutate content prompts, templates, model versions, or publication schedules.
- Existing `ddl-auto: update` manages the new entity table; Flyway is disabled in the current configuration.

## Integration boundary
The active-profile endpoint is the read contract for Content Generator. Automatic prompt/template adaptation is deferred until profile quality and human approval workflows are validated.
