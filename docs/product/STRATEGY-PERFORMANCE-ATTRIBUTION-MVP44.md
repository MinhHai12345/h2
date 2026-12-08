# MVP-44 — Editorial Strategy Performance Attribution

## Objective
Measure publication performance associated with the editorial strategy profile version stored on each content draft.

## API
`GET /api/fb/publications/performance/strategy-attribution?from=&to=`

The report groups published content by:
- strategy profile version (null means the draft predates strategy-aware generation or had no active profile);
- publication channel.

## Metrics
- publication count and sample qualification;
- views, reactions, forwards and comments;
- interaction rate (interactions / views);
- comparison eligibility when at least two strategy profile versions meet the configured minimum sample size in the same channel.

## Guardrails
- Uses the latest observation at or before the report end for each publication.
- Only successfully published content in the requested publication window is included.
- Defaults to the latest 30 days and caps the range at 93 days.
- Minimum sample size uses `app.publication.performance.minimum-sample-size` (default 5).
- Unprofiled drafts are shown as a baseline cohort but are not treated as a strategy version.
- Results are observational associations, not causal impact. Comparisons are only marked eligible within the same channel.
- Does not change active strategy profiles, draft generation, review, or publication behavior.
