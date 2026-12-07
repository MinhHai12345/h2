# Match Analytics Data Readiness Gate

## Purpose

Prevent a pre-match model from producing xG estimates or probabilities from an undersized historical sample. The gate runs inside the analytics application service before the probability calculator and before player-impact adjustment.

## Minimum evidence

For both the home and away teams, the current MVP requires:

- At least 2 completed, score-complete historical matches in the same season before the target kickoff.
- At least 2 non-null historical `ALL / expectedGoals` observations for expected goals for.
- At least 2 non-null historical `ALL / expectedGoals` observations for expected goals against.

Historical fixtures at or after the target kickoff are excluded. A numeric zero is a valid observation; only null values are missing.

## Outcomes

- `READY`: every team-level requirement is met; the existing Poisson/EMA calculation can proceed.
- `INSUFFICIENT_DATA`: one or more requirements are missing. Expected-goals estimates and probabilities remain null, and the persisted reason reports the observed and required sample counts.

The content generator already maps `INSUFFICIENT_DATA` analytics to `BLOCKED_INSUFFICIENT_DATA`, so these records cannot become publishable drafts.

## Operational notes

- Rebuild analytics after historical-statistics backfill using the existing season analytics refresh endpoint.
- The model version is incremented to `poisson-ema-player-impact-readiness-v3` because the input eligibility contract has changed.
- The defaults are minimum operational floors, not evidence of statistical robustness. They can be tuned with:
- `app.analytics.readiness.minimum-history-matches` (default: `2`)
- `app.analytics.readiness.minimum-xg-observations` (default: `2`)

Recalibrate these values with historical model evaluation before production use.
