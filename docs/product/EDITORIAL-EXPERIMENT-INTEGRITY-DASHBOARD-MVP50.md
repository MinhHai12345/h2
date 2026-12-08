# Editorial Experiment Integrity Dashboard — MVP-50

## Purpose

Expose a read-only integrity view for editorial experiments. This complements allocation audit (MVP-49), balanced assignment (MVP-48), performance measurement (MVP-46), and statistical evaluation (MVP-47).

## API

`GET /api/fb/content/experiments/{experimentId}/integrity`

The endpoint reports:

- assignment count and assignment share by variant;
- allocation imbalance (maximum minus minimum assigned drafts);
- automatic allocation audit metadata coverage;
- assignment count with an idempotency request key;
- assignments referencing unknown variants;
- published drafts and publications with eligible performance snapshots;
- transparent findings and a statistical-data-readiness flag.

## Definitions

An assignment is counted as audit-complete when allocation sequence, algorithm version, and pre-allocation variant-count snapshot are all present. Manual and legacy assignments can legitimately lack these fields; the report surfaces this rather than rewriting historical records.

Performance coverage reuses the existing performance measurement service and its comparable 24–72 hour observation window. Draft experiments do not request performance measurements.

`statisticalDataReady` means every configured variant meets the experiment's minimum observed-publication sample size, at least two variants exist, and no assignment references an unknown variant. It does **not** mean statistical significance, adequate power, randomization, or causal validity. Existing assignment modes may include manual selection and can retain selection bias.

The dashboard is read-only and does not mutate assignment, publication, or performance data.
