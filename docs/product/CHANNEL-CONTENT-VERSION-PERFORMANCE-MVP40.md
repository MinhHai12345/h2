# MVP-40 — Channel-aware Content Version Performance

## Objective
Compare observed performance for content-draft revisions within the same channel, model version, and template version family. This makes revision performance visible without adding an experiment registry or changing publication workflows.

## API
`GET /api/fb/publications/performance/content-versions?from={ISO-8601}&to={ISO-8601}`

Defaults to 30 days and rejects windows longer than 93 days or future end dates.

## Measurement rules
- Uses the latest observation at or before the report end for each publication.
- Includes confirmed PUBLISHED publications only.
- Groups by channel, model version, template version, and draft revision.
- Applies the existing configurable minimum sample size.
- Marks a revision comparison eligible only when at least two revisions in the same channel/model/template family independently meet the sample threshold.
- Sorts qualified variants first, then interaction rate and views.

## Interpretation limits
This is observational performance reporting, not a randomized or controlled experiment. Different revisions may have been published at different times or for different matches. The report must not be interpreted as proof that a revision caused better engagement.

## Scope
No schema migration, no automatic selection of a winning revision, and no changes to content generation or publication scheduling.
