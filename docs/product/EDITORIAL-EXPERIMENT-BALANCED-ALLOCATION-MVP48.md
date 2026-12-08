# MVP-48 — Balanced Editorial Experiment Allocation

## API
`POST /api/fb/content/experiments/{experimentId}/assignments/allocate`

Request:
```json
{ "draftId": 123 }
```

## Allocation policy
- Accepts only a RUNNING experiment and an APPROVED draft.
- Rejects a draft already assigned to the same experiment.
- Selects a variant with the lowest current assignment count.
- Breaks ties deterministically from experiment and draft identifiers.
- Uses a pessimistic write lock on the experiment row, serializing allocations within an experiment and preventing concurrent requests from selecting based on the same stale counts.
- Retains the existing unique database constraint on (experiment_id, draft_id) as a final integrity guard.

## Scope and safeguards
- Existing manual assignment API remains available for controlled editorial workflows.
- Allocation is balanced by assignment count, not randomized and not stratified by topic or match.
- This improves count balance but does not establish causal validity or guarantee comparable content.
