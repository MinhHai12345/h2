# MVP-49 — Experiment Allocation Audit & Idempotency

## API
`POST /api/fb/content/experiments/{experimentId}/assignments/allocate`

Optional header: `Idempotency-Key: <stable-client-key>`

## Persisted allocation audit
Each automatic allocation stores:
- monotonically increasing sequence within an experiment;
- allocation algorithm version (`BALANCED_LEAST_ASSIGNED_V1`);
- pre-allocation assignment counts for every variant;
- request key, when supplied by the client.

Manual assignments remain compatible and leave automatic-allocation audit fields null.

## Retry behavior
- Repeating the same request key and draft returns the original assignment.
- Reusing a request key for a different draft is rejected.
- The experiment row is pessimistically locked during idempotency lookup, selection, and insert.
- Database unique constraints protect draft uniqueness, request-key uniqueness, and allocation sequence uniqueness.

## Interpretation
The audit makes allocation decisions reconstructable from the recorded counts and algorithm version. It does not imply random assignment, causal validity, or statistical comparability.
