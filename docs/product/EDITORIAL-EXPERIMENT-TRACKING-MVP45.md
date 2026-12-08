# MVP-45 — Editorial Experiment Tracking

## Objective
Introduce a controlled workflow for comparing editorial content variants without changing the current generation or publication pipeline.

## Lifecycle
- DRAFT: experiment and 2–5 variant definitions are created.
- RUNNING: approved content drafts can be assigned once to a variant.
- COMPLETED: no additional assignments are accepted.
- ARCHIVED: reserved for a later lifecycle extension; no archive endpoint is exposed yet.

## API
- `POST /api/fb/content/experiments` — create an experiment with hypothesis, channel, minimum sample size and 2–5 variants.
- `POST /api/fb/content/experiments/{id}/start` — start assignment.
- `POST /api/fb/content/experiments/{id}/assignments` — assign one approved draft to one variant.
- `POST /api/fb/content/experiments/{id}/complete` — close assignment.
- `GET /api/fb/content/experiments/{id}` and `GET /api/fb/content/experiments` — inspect experiment and per-variant assigned sample counts.

## Controls
- Only approved drafts can be assigned.
- A draft can be assigned once per experiment.
- Variant keys are unique within an experiment.
- An experiment requires 2–5 variants before it can start.
- Minimum sample size is stored per experiment; the report marks each variant when its assigned sample reaches the threshold.
- Assignment counts are exposure planning metadata only. They do not imply publication or measured performance.
- No automatic allocation, content mutation, publication, or strategy-profile activation occurs.

## Next increment
MVP-46 should connect experiment assignments to published publication records and their performance snapshots, then report outcome metrics only when observation windows and sample sizes are adequate.
