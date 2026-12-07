# MVP-14 – Model Comparison & Selection

## Purpose

Compare model versions on the exact same evaluated fixtures to avoid ranking bias from different sample composition.

## Endpoint

`GET /api/v1/seasons/{seasonId}/model-evaluation/comparison?provider=SOFASCORE&minimumSampleSize=30`

## Comparison rules

- Include evaluated prediction snapshots only.
- For each model version and match, use the latest snapshot by `computedAt`.
- Intersect match IDs across every compared model version; every model is measured on this common fixture set.
- A model needs at least the configured minimum common fixture count to be eligible for selection.
- Goal metrics have their own coverage count and are ranked only when their goal-metric sample meets the same minimum.
- Rank each metric independently, lower is better. Tied metric values share the same rank.
- No composite score or automatic model activation is produced.

## Metrics

- Average multiclass Brier score.
- Average multiclass log loss.
- Mean absolute expected-goals error.
- Average Poisson negative log likelihood.

## Interpretation

The comparison is descriptive, not a guarantee of future performance. A low sample count blocks model selection; the report still exposes the common sample size and reason. Use the same season, provider and minimum sample threshold when comparing successive reports.
