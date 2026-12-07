# H2 Repository Review

- Review date: 2026-12-07
- Repository: [MinhHai12345/h2](https://github.com/MinhHai12345/h2)
- Reviewed branch: `main`
- Reviewed commit: `a70504bcb3730a727f8e0f76e2eebb263c213fa3`
- Runtime baseline: Java 17, Spring Boot 3.4.5, Maven, MySQL, Quartz, Playwright
- Review type: source-tree, configuration, architecture, ingestion, workflow, analytics and test-coverage review

## 1. Executive summary

H2 is a Java 17 / Spring Boot modular monolith for canonical football data ingestion, statistical analysis and (planned) social publishing. The repository has a meaningful foundation: canonical master data, provider identity mapping, SofaScore ingestion, match observations, workflow orchestration, data-readiness checks, analytics and model evaluation are represented in source code and unit tests.

The project is not yet end-to-end complete. The most important gaps are operational safety and reproducibility of database schema, ingestion observability, production-grade provider session concurrency, and the unimplemented content/publication modules.

The current codebase should be treated as a strong data and analytics foundation, not yet as a fully production-ready automated content publishing platform.

## 2. Repository snapshot

At the reviewed commit:

- 465 paths in the recursive Git tree.
- 11 business module directories are present: analytics, content, identity, ingestion, masterdata, match, operations, player, provider, publication and workflow.
- The implemented source is concentrated in masterdata, identity, provider, ingestion, match, player, workflow, analytics and operations.
- `content` and `publication` currently contain only placeholder files; no working generation or delivery implementation was found in the source tree.
- There are 109 Java test files in the test tree. Coverage is strongest around provider clients/mappers, ingestion application services, analytics calculators and workflow services.
- The only configured GitHub Actions workflow runs Maven tests and Spotless formatting checks on pull requests and pushes to `main`.
- The repository has a Flyway dependency and migration location, but no versioned SQL migration scripts; Flyway is disabled and Hibernate DDL auto-update is enabled.
- The reviewed `main` snapshot includes the merged match data-quality report work (PR #80).

## 3. Current architecture

### 3.1 Layered modular monolith

The package root is `com.h2football`. The implementation generally follows module-local application/domain/repository boundaries with API controllers at module edges.

| Module | Current responsibility | Assessment |
|---|---|---|
| masterdata | Canonical leagues, seasons, teams, coaches, venues, team-season relationships and standings | Core foundation implemented |
| identity | Provider external identities, aliases, reconciliation and provider mappings | Implemented; critical for safe multi-provider joins |
| provider | SofaScore browser/API client, DTOs, URL construction, mapping and other provider client foundations | SofaScore is the primary implemented provider |
| ingestion | Master data, season matches, match details, incidents, lineups, match/player statistics and roster ingestion | Broad SofaScore ingestion coverage |
| match | Canonical matches, results, incidents, lineups and match observations | Implemented |
| player | Player records, team membership and season statistics | Implemented foundation |
| workflow | Workflow definitions, stages, execution, checkpoints, leases, retries and readiness | Implemented foundation |
| operations | Quartz job registration and execution visibility | Implemented foundation |
| analytics | Match probabilities, xG, EMA form, player impact, team/player performance and model evaluation | Implemented foundation |
| content | Planned editorial/content generation | Placeholder only |
| publication | Planned social platform delivery | Placeholder only |

### 3.2 Dependency direction

The intended dependency direction is sound:

1. API and scheduler entry points invoke application services.
2. Application services orchestrate use cases and transaction boundaries.
3. Domain models own canonical invariants.
4. Repositories are owned by their business modules.
5. Provider-specific DTOs are mapped before data enters canonical models.
6. Analytics reads persisted canonical observations rather than scraping providers.

Continue enforcing these boundaries. In particular, do not let provider modules write directly to canonical repositories, and do not make controllers own synchronization or statistical logic.

## 4. Data ingestion and canonical data

### Strengths

- Canonical league, season and team identifiers are separated from provider identifiers through `ExternalIdentity`.
- Current-season match synchronization resolves SofaScore league and season IDs through external identity mappings instead of assuming canonical IDs equal provider IDs.
- The current-season match service isolates failures by season and reports discovered, created and updated match counts.
- Team-season membership and player roster ingestion are represented separately from canonical team/player records.
- Match details are decomposed into statistics, incidents, lineups and player statistics rather than one unstructured match payload.
- Provider-specific mapping and standardization have dedicated classes and tests.
- Data readiness checks include match completion, score validity, xG, lineups, incidents, player-stat coverage, freshness and data-quality issues.

### Gaps and risks

1. **No durable ingestion-attempt ledger.** A readiness report can show coverage and freshness, but the schema does not preserve a per-resource fetch outcome such as success, confirmed-empty, transient failure, parse failure or not-requested. Therefore missing data cannot always be distinguished from a successful provider response with no observations.
2. **Partial ingestion is difficult to audit.** Season-level results and logs are useful, but there is no consistent persisted run/attempt record with provider, resource, external key, timestamps, outcome, retry count and error category.
3. **Provider contract drift needs explicit detection.** Keep fixture samples and mapper contract tests for every important endpoint. Alert on structural parse failures instead of silently accepting a partial mapping.
4. **Idempotency must be tested at database level.** Application tests cover use cases, but the critical guarantee is that repeated ingestion cannot create duplicate canonical matches, observations, lineups or external identities under concurrent execution.
5. **Source provenance should remain queryable.** Preserve provider, external ID, fetched/observed time and mapping/version information wherever a canonical observation is derived from provider data.

## 5. Workflow and scheduling

The workflow module already contains definitions, stage handlers, run persistence, checkpoints, leases, retry handling and Quartz dispatch. This is the right direction for long-running ingestion and analytics workflows.

Areas to harden:

- Confirm lease renewal for stages that can exceed the current four-hour lease duration; a lease should not expire while a healthy worker is still executing.
- Ensure retries are classified. Retrying transient network failures is useful; retrying deterministic validation rejection without changed input is not.
- Make recovery behavior observable: queued, running, retrying, failed, rejected, succeeded and abandoned runs should be queryable with stage-level duration and error category.
- Verify Quartz JDBC schema initialization and clustered deployment behavior before running multiple application instances.
- Add integration tests for process restart, duplicate dispatch, lease expiry and concurrent execution. Unit tests alone cannot prove distributed scheduling behavior.

## 6. Database and configuration review

### Critical findings

| Priority | Finding | Evidence | Risk |
|---|---|---|---|
| P0 | Default admin API key is `hv` | `app.ingestion.operations.api-key: ${INGESTION_ADMIN_API_KEY:hv}` | A deployment without an environment override uses a guessable credential |
| P1 | SofaScore is enabled by default in application config | `SOFASCORE_ENABLED:true` | Local or production startup can launch browser/provider activity unexpectedly |
| P1 | Browser is headed by default | `SOFASCORE_HEADLESS:false` | Unattended/server environments may fail or require a display |
| P1 | Default DB name conflicts with documented schema | application default is `h2`, while README and `.env.example` specify `h2_football` | Accidental connection to the wrong schema |
| P1 | Schema management contradicts repository documentation | Hibernate `ddl-auto:update`, Flyway disabled, no SQL migration scripts | Runtime schema mutation is implicit and deployments are not reproducible |
| P1 | Quartz schema initialization is set to `always` | `spring.quartz.jdbc.initialize-schema: always` | Must be verified carefully against the exact Quartz SQL script and deployment lifecycle |
| P2 | Production profile contains only logging overrides | `application-prod.yml` | Production-specific safety and operational settings are not explicit |

### Safe changes implemented with this review

- Remove the weak fallback API key. An absent key now disables protected ingestion/operations API access (503) instead of authenticating with a known default.
- Disable SofaScore by default; enable it explicitly through environment configuration.
- Default Playwright to headless mode for server-safe operation.
- Align the fallback database name, username and local-development password with the documented `h2_football` Docker Compose defaults.

### Database migration blocker

Flyway must not simply be enabled as a quick fix: the repository currently has no baseline migration scripts for the existing entity model. First generate and review a baseline schema from the actual JPA mappings, verify indexes/constraints and Quartz tables, then introduce versioned migrations. Only after that should Hibernate move from `update` to `validate` (or `none`, depending on the migration/test strategy) and Flyway become authoritative.

Do not point H2 at the legacy MMO schema. Keep the new `h2_football` schema isolated.

## 7. Analytics and model quality

### Implemented capabilities

- Poisson goal distributions and match outcome probabilities.
- EMA-based recent form.
- Expected-goals adjustments using form and player-impact signals.
- Match Attractiveness Index.
- Player impact and player/team performance aggregations.
- Immutable model prediction snapshots and model-version separation.
- Evaluation metrics including multiclass Brier Score, Log Loss and confidence calibration.

### Recommendations

1. Persist the exact feature snapshot used for each prediction, including input match set, provider, data cutoff time, feature version and missing-data coverage.
2. Add temporal-leakage tests: every feature used for a pre-match prediction must be derived strictly from observations available before kickoff.
3. Add rolling-origin backtests by season and competition; do not rely on random train/test splits for time-dependent football data.
4. Report metrics by competition, season, forecast horizon and coverage cohort.
5. Track calibration drift and sample size beside every metric. A score without its sample count and evaluation window is not actionable.
6. Version the MAI and feature formulas explicitly, just as model prediction snapshots are versioned.
7. Test probability invariants (range, sum-to-one, monotonicity and edge cases) and compare numerical implementations against trusted reference calculations.

## 8. Content generation and social publishing

These modules are not implemented in the reviewed source snapshot. Their future design should follow the existing module boundaries:

- Content generation consumes persisted match analytics and source evidence; it must not fetch providers or recalculate model features.
- Each factual claim should retain the canonical match/observation reference, provider source and observed timestamp.
- Editorial review and approval must be distinct from automated generation.
- Publication must accept only approved content with complete evidence and an explicit target channel.
- Delivery attempts need durable status, timestamps and provider response metadata.
- Unknown delivery outcomes must be reconciled by an operator before another send is attempted. Do not automatically resend an ambiguous Telegram request because the remote platform may have accepted the first request.

Do not create a large content/publication framework until the data-readiness and analytics provenance contracts are stable.

## 9. Testing and CI

Current test structure is substantial for a young codebase, but most visible tests are unit tests. Add a small number of high-value integration tests:

- MySQL-compatible persistence tests for uniqueness and idempotent upserts.
- Flyway migration-from-empty and migration-upgrade tests once migrations exist.
- Spring context startup test with safe defaults and missing credentials.
- API authentication tests for missing, invalid and valid keys.
- Workflow recovery after process interruption and lease expiration.
- Concurrent duplicate ingestion for the same provider resource.
- End-to-end season ingestion test using recorded provider fixtures (no live provider dependency).
- Temporal-leakage and rolling-origin model evaluation tests.

CI should eventually separate fast unit tests from slower integration tests, run static analysis, and publish test reports. Keep the existing Java 17 and Spotless checks.

## 10. Prioritized implementation roadmap

### P0 — Safety and reproducibility
1. Remove insecure configuration defaults. (Included in this change.)
2. Align all environment defaults and document required secrets. (Included in this change.)
3. Build and review the initial Flyway baseline; then remove Hibernate schema auto-update.
4. Make Quartz schema lifecycle explicit and validate it for single-node and clustered modes.

### P1 — Ingestion reliability
1. Add a durable ingestion run and attempt ledger.
2. Distinguish success, confirmed-empty, transient failure, permanent failure and parse failure.
3. Add provider fixture/contract tests and concurrent idempotency integration tests.
4. Expose ingestion health, latest success, stale resources and failure rates.

### P2 — Analytics trustworthiness
1. Persist prediction feature snapshots and provenance.
2. Add temporal-leakage protection and rolling-origin backtests.
3. Add model calibration/drift reports segmented by competition and season.

### P3 — Product delivery
1. Implement content generation from approved analytics/evidence contracts.
2. Add editorial review and approval lifecycle.
3. Implement publication adapters and durable delivery/reconciliation.
4. Add operational dashboard after APIs and state transitions stabilize.

## 11. Immediate next task

The next engineering task should be **database schema baseline and migration governance**. It is a prerequisite for safe deployments and for the ingestion-attempt ledger. Do not implement the ledger before deciding its Flyway-managed schema and uniqueness constraints.

## 12. Review limitations

This review is based on the repository tree and selected source/configuration files at the commit listed above. It is not a claim that the application was compiled or that the complete test suite was executed. Runtime behavior, SQL query plans, actual database constraints and provider responses still require execution-level verification.
