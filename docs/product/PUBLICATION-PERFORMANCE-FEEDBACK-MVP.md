# MVP-12 – Publication Performance and Feedback Loop

## Objective

Capture periodic performance observations for confirmed Telegram publications and compare results by content model/template version. H2 does not assume Telegram exposes historical analytics for every channel configuration; observations can be submitted from an authorized operational process or manually reviewed source.

## Data

Each immutable observation stores:
- Publication and observation timestamp
- Views, reactions, forwards and comments
- Observation source

A unique key on publication, observation timestamp and source makes ingestion idempotent. Re-submitting the same values returns the existing observation; conflicting values for the same observation key are rejected.

## API

- `POST /api/fb/publications/{publicationId}/performance-snapshots`
- `GET /api/fb/publications/performance/summary?from={ISO-8601}&to={ISO-8601}`

The summary selects the latest observation at or before the reporting end time for each publication, filters publications by their publication timestamp, then aggregates by model and template version.

Interaction rate is calculated as:

`(reactions + forwards + comments) / views * 100`

When views are zero, the rate is zero. This is a descriptive interaction rate, not a causal measure of content quality or a measure of match-analysis accuracy.

## Operational constraints

- Only confirmed PUBLISHED Telegram records can receive observations.
- Observations are append-only; corrections require a later observation.
- Metrics must be non-negative and timestamps cannot be in the future.
- The initial version does not fetch Telegram metrics automatically or claim complete analytics coverage.
- Manual SQL migration is required before deploying the entity; back up the database first.

## Next feedback iteration

After collecting a sufficient number of observations, add sample-size thresholds and compare model/template versions across comparable publication cohorts. Do not automatically change analytics model weights based on raw interaction rate alone.
