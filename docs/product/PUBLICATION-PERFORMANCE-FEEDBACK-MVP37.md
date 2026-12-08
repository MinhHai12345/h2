# MVP-37 — Publication Performance Feedback Quality

## Objective

Prevent small publication cohorts from being interpreted as reliable model/template performance comparisons. The report now communicates its minimum sample requirement and explicitly marks whether each version cohort meets it.

## Behavior

- Default minimum sample size: 5 confirmed publications per model/template version.
- Configurable with `app.publication.performance.minimum-sample-size`.
- Allowed configuration range: 1–10,000.
- Each version result includes `minimumSampleSize` and `sampleSizeQualified`.
- Cohorts below the threshold remain visible for transparency, but consumers must not treat them as qualified comparisons.
- Reporting windows are limited to 93 days; the existing default remains 30 days.
- Interaction rate remains descriptive: (reactions + forwards + comments) / views × 100. It does not establish causality or model accuracy.

## API

Existing endpoint remains unchanged:

`GET /api/fb/publications/performance/summary?from={ISO-8601}&to={ISO-8601}`

Each item in `versions` now includes:

- `minimumSampleSize`: configured cohort threshold.
- `sampleSizeQualified`: true when publicationCount meets the threshold.

## Configuration

```yaml
app:
  publication:
    performance:
      minimum-sample-size: 5
```

## Architecture and migration

- Application-layer validation and cohort qualification only.
- No entity, repository, or schema changes.
- No automatic model-weight adjustment or automated editorial decision.
- Existing observations and APIs remain backward-compatible apart from additive response fields.

## Validation

Unit tests cover under-threshold cohorts, qualified cohorts, and reporting windows exceeding 93 days.
