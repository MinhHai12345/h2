# MVP-47 — Editorial Experiment Statistical Evaluation

## API
`GET /api/fb/content/experiments/{id}/statistical-evaluation`

## Output
- Approximate 95% confidence interval for interactions per 1,000 views by variant.
- Pairwise rate differences and their approximate 95% confidence intervals.
- Pairwise interval flag indicating whether the interval excludes zero.
- No interval is emitted for variants below the observed-publication threshold or with zero views.

## Method
- Treats reactions + forwards + comments as interaction events and views as exposure.
- Uses a normal approximation to a Poisson rate with a continuity floor for zero-event samples.
- Pairwise uncertainty assumes independent variant observations.
- Existing MVP-46 sample qualification remains a hard prerequisite for comparisons.

## Interpretation safeguards
- Confidence intervals quantify sampling variability only.
- They do not correct manual assignment, selection bias, channel timing, content differences, or other confounders.
- An interval excluding zero is not proof of causality and is not a substitute for a pre-registered experiment.
- No automatic editorial strategy changes or publication decisions are made.
