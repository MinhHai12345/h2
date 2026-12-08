# MVP-39 — Editorial Strategy Recommendation Engine

## Objective
Convert measured content-pillar performance into transparent, evidence-qualified editorial experiments. This is decision support, not autonomous scheduling or a guarantee of future performance.

## API
`GET /api/fb/publications/performance/editorial-strategy?from={ISO-8601}&to={ISO-8601}`

Date range defaults and validation are inherited from the content performance intelligence service (30-day default, 93-day maximum).

## Recommendation rules
- Only pillars meeting the configured minimum sample size are eligible.
- UNCLASSIFIED evidence is excluded from recommendations.
- Eligible pillars are ranked by interaction rate descending, then views descending, then pillar name.
- Each recommendation includes the supporting publication count, views, interaction rate, threshold, and evidence level.
- Suggested formats and actions are editorial experiments, not automatic production changes.
- If no pillar qualifies, the report explicitly advises continued measurement rather than guessing.

## Scope
- Reuses MVP-38 intelligence aggregation.
- No database changes, no automatic content generation, no changes to publication schedules.
