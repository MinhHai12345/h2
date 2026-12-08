# MVP-38 — Content Performance Intelligence

## Objective
Turn measured publication feedback into descriptive editorial insights grouped by the content pillars already represented by draft evidence. This is an analytics report, not an automated editorial decision.

## API
`GET /api/fb/publications/performance/intelligence?from={ISO-8601}&to={ISO-8601}`

Both dates are optional. The default window is the latest 30 days; the maximum is 93 days.

## Cohorts
- EXPECTED_GOALS
- FORM_COMPARISON
- OUTCOME_DISTRIBUTION
- GOALS_PROFILE
- MATCH_ATTRACTIVENESS
- UNCLASSIFIED (drafts without recognized evidence keys)

A publication can contribute to more than one pillar when its evidence supports multiple themes. Therefore pillar publication counts are not mutually exclusive and must not be summed to infer unique publications.

## Metrics and qualification
Each cohort reports publication count, views, reactions, forwards, comments, interaction rate, configured minimum sample size, and sample qualification. Interaction rate is (reactions + forwards + comments) / views × 100. Cohorts below the minimum remain visible but are not qualified for comparison.

The minimum sample size uses `app.publication.performance.minimum-sample-size` (default 5). Only the latest observation per publication at or before the report end is used. Only confirmed published publications inside the requested publication-time window are included.

## Architecture
- Read-only application service over existing performance snapshots and draft evidence.
- No schema migration or changes to generation/publication workflows.
- Evidence keys are mapped explicitly; unknown evidence remains visible as UNCLASSIFIED.
