# MVP-29 — Content Pillar Engine

## Objective

Turn one upcoming match and its persisted analytics snapshot into several evidence-backed editorial angles. The service is deterministic and read-only: it does not call external providers, generate full drafts, approve content, or publish.

## API

`GET /api/fb/content/pillars?matchId=123&provider=SOFASCORE`

The endpoint returns only pillars whose required analytics fields are present. Analytics must have status `READY`. Missing analytics produces an explicit not-found error through the existing exception handling; insufficient analytics returns an empty list.

## Pillars

| Pillar | Required fields | Suggested format |
|---|---|---|
| EXPECTED_GOALS | homeExpectedGoals, awayExpectedGoals | INFOGRAPHIC |
| FORM_COMPARISON | homeFormIndex, awayFormIndex | CAROUSEL |
| OUTCOME_DISTRIBUTION | homeWinProbability, drawProbability, awayWinProbability | DATA_STORY |
| GOALS_PROFILE | bothTeamsScoreProbability, over25Probability | SHORT_VIDEO |
| MATCH_ATTRACTIVENESS | matchAttractivenessIndex | EDITORIAL_POST |

Each pillar includes an editorial question, priority score, model version, analytics timestamp and the exact source field/value evidence used.

## Priority score

The score is a deterministic editorial ordering heuristic based on a fixed pillar weight and evidence completeness. It is not an audience-reach forecast, a match-outcome probability, or a revenue estimate. It can be recalibrated later using observed publication performance.

## Architecture and constraints

- Controller delegates to application service.
- Application service reads MatchAnalyticsRepository.
- No new persistence model or database migration.
- No mutation of ContentDraft and no external LLM calls.
- Existing draft evidence, quality, review, approval and publication lifecycle remain unchanged.
