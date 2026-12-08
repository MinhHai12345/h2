# MVP-41 — Content Performance Feedback Brief

## Objective
Create one read-only feedback artifact that connects content-pillar performance with eligible revision comparisons. The brief is intended for editorial review and future content-generation planning.

## API
`GET /api/fb/publications/performance/feedback-brief?from={ISO-8601}&to={ISO-8601}`

The reporting window, sample threshold, and latest-observation rules are inherited from MVP-38 and MVP-40.

## Output
- Pillar feedback: publication count, views, interaction rate, sample qualification, and a suggested next editorial action.
- Revision feedback: channel, model version, template version, revision, metrics, and comparison eligibility.
- Overall guidance that distinguishes sufficient exploratory evidence from insufficient evidence.
- Explicit interpretation note explaining observational limitations.

## Guardrails
- No automatic changes to generation prompts, templates, or publication schedules.
- No causal claims based on observational metrics.
- Revision comparisons are included only when at least two revisions in the same channel/model/template family meet the sample threshold.
- No league segmentation is claimed because the current publication performance aggregation does not yet expose a reliable league-level cohort.

## Architecture
A read-only application service composes the existing content intelligence and version-performance services. No schema migration.
