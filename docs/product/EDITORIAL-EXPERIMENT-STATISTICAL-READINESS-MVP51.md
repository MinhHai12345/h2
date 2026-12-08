# Editorial Experiment Statistical Readiness Gate — MVP-51

## API

`GET /api/fb/content/experiments/{experimentId}/statistical-readiness`

The endpoint combines the experiment integrity dashboard (MVP-50) and the existing statistical evaluation (MVP-47) into an explicit readiness decision.

## Statuses

- `BLOCKED`: one or more required data conditions are not met.
- `READY_WITH_WARNINGS`: required data conditions are met, but assignment balance or audit metadata requires review.
- `READY`: required data conditions are met and no current integrity warnings were detected.

## Blocking conditions

- Fewer than two configured variants or no assignments.
- An assignment refers to an unknown variant.
- The performance measurement service does not consider the comparison eligible.
- Any variant is below the experiment's configured minimum count of observed publications with eligible snapshots.
- A confidence interval cannot be produced for every variant (including missing view exposure).

## Warnings (not automatic blockers)

- Assignment imbalance.
- Missing allocation audit metadata, which may occur for manual or legacy assignments.

Missing audit metadata is surfaced as a warning rather than a blocker because historical/manual assignments can be legitimate. The warning explicitly calls for review of possible selection bias.

## Interpretation

A passed gate permits consumers to inspect the existing estimates; it does not certify statistical significance, statistical power, random allocation, or causal validity. The underlying comparison remains observational. This endpoint is read-only and does not alter experiment state or historical assignments.
