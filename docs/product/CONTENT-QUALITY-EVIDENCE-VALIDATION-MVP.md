# MVP-11 – Content Quality and Evidence Validation

## Quality gate

Before approval, H2 validates generated content against immutable evidence and the captured analytics calculation timestamp.

The deterministic validator checks:
- Evidence exists for both xG values, all displayed probabilities, MAI, both EMA values, and both historical match counts.
- Evidence source type, source analytics ID, source field, and numeric value are valid.
- Each rendered statistical metric is present in the body using the template's display rounding rules.
- The current analytics row still has the calculation timestamp captured by this draft revision.
- Analytics remains in READY state.

A failed check blocks approval. Existing approved/published revisions are not rewritten. If analytics is rebuilt, generate and review a new draft revision.

## API

- `GET /api/fb/content/drafts/{draftId}/quality` returns pass/fail, blockers, and warnings.
- `GET /api/fb/content/drafts/{draftId}/readiness` includes quality blockers.
- `POST /api/fb/content/drafts/{draftId}/approve` rejects drafts that fail validation.

## Scope

Validation is deterministic and explicitly covers the current Vietnamese Match Preview template. It is not general natural-language fact checking. Extend the claim registry and tests whenever the template introduces another numerical metric.
