# Scoreline Distribution

The scoreline distribution endpoint derives a 0–10 goal grid from an existing
ready Match Analytics snapshot. It does not fetch provider data, recalculate
historical features, or persist a second prediction snapshot.

## Endpoint

`GET /api/v1/matches/{matchId}/scoreline-distribution?provider=SOFASCORE`

The provider defaults to `SOFASCORE`. The response contains:

- The expected-goals inputs used by the distribution.
- A normalized 11 × 11 scoreline probability grid.
- Aggregated home-win, draw and away-win probabilities.
- The five most likely scorelines.
- Shannon entropy of the scoreline distribution as a measure of outcome
  dispersion.

The grid is normalized over the configured 0–10 goal support. This makes the
returned scoreline probabilities sum to one within the supported domain.
Values outside that support are represented proportionally by the truncated
Poisson distribution's normalization and should not be interpreted as
individual scorelines.

## Data readiness

The use case requires a persisted Match Analytics snapshot with status
`READY` and non-null home and away expected goals. It does not manufacture a
distribution when historical xG coverage is insufficient.

## Layering

The API controller delegates to the application service. The application
service reads the canonical analytics snapshot and delegates probability
calculation to a stateless calculator. The calculator has no persistence,
provider, or web dependencies.
