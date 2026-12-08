# MVP-46 — Editorial Experiment Performance Measurement

## API
`GET /api/fb/content/experiments/{id}/performance`

## Attribution
- An assignment is connected to a publication through its content draft and the experiment channel.
- Only publications in PUBLISHED state are counted as published.
- A performance observation is eligible when it is between 24 and 72 hours after publication.
- The first eligible snapshot is used per publication to avoid repeatedly counting cumulative observations.
- Each variant reports assigned drafts, published items, observed items, views, reactions, forwards, comments and interaction rate.
- Comparison is eligible only when at least two variants meet the experiment's minimum observed-publication sample size.

## Interpretation safeguards
- Assignment counts are not publication counts or performance observations.
- A missing publication or missing eligible snapshot does not count toward the measured sample.
- Results are descriptive observational metrics, not causal estimates.
- Variant assignment is manual in this MVP; selection bias may remain.
- No automatic allocation, publishing, or editorial strategy changes occur.
