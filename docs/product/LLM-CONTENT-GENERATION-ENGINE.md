# LLM Content Generation Engine

## Purpose and boundaries

The Content module may use an OpenAI Chat Completions-compatible endpoint to transform a
deterministic match-preview draft into social-ready editorial copy. The provider is disabled
by default. Deterministic copy remains the fallback and the analytics snapshot remains the
only source of football facts. Human review is still required before publication.

## Configuration

| Environment variable | Default | Purpose |
|---|---:|---|
| `CONTENT_LLM_ENABLED` | `false` | Explicitly enables the provider |
| `CONTENT_LLM_BASE_URL` | OpenAI-compatible v1 URL | API base URL |
| `CONTENT_LLM_API_KEY` | empty | Secret API key |
| `CONTENT_LLM_MODEL` | empty | Model identifier |
| `CONTENT_LLM_PROVIDER_NAME` | `openai-compatible` | Provider label |
| `CONTENT_LLM_TIMEOUT_MILLIS` | `20000` | Request timeout |
| `CONTENT_LLM_MAX_TOKENS` | `1800` | Completion ceiling |
| `CONTENT_LLM_DAILY_TOKEN_BUDGET` | `100000` | Daily admission budget (estimated input + completion ceiling) |
| `CONTENT_LLM_MAX_CONCURRENT_REQUESTS` | `2` | Per-instance concurrency ceiling |
| `CONTENT_LLM_CIRCUIT_BREAKER_FAILURE_THRESHOLD` | `5` | Consecutive failure threshold |
| `CONTENT_LLM_CIRCUIT_BREAKER_OPEN_DURATION_MILLIS` | `30000` | Circuit cooldown |
| `CONTENT_LLM_INPUT_COST_USD_PER_1K` | `0` | Configured input price per 1K tokens |
| `CONTENT_LLM_OUTPUT_COST_USD_PER_1K` | `0` | Configured output price per 1K tokens |

Inject credentials through deployment secrets. Never commit keys. Cost is estimated only when
the provider returns token usage and the deployment supplies model-specific prices. A zero
price configuration is intentionally not an assertion that generation is free.

## Evidence, prompt-injection and output controls

- The prompt system message treats all match context, baseline copy and evidence as untrusted
  data. User data is serialized as JSON rather than interpolated as instruction text.
- Request fields have explicit size and collection limits.
- The adapter requests JSON mode, then requires exactly two string properties: `title` and
  `body`. Title is limited to 200 characters, body to 8,000 characters, and the response
  envelope to 64 KiB.
- The evidence validator rejects unsupported numeric tokens and missing canonical evidence
  values. The existing draft quality gate is run again after replacement.
- The editorial evaluator scores readability and social-format suitability. Low-scoring
  output is rejected; it is not sent directly to publication.
- Malformed, oversized, unsupported, rejected, timed-out or unavailable output retains the
  deterministic baseline.

## Operations and observability

Each attempt is recorded in `content_generation_runs`: status, provider/model, prompt and
completion token counts, latency, configured-price cost estimate, editorial score and a
sanitized failure code. Prompt text, generated copy and credentials are not stored in this
history table.

The budget uses persisted successful token usage since UTC midnight and an in-process
semaphore for concurrency. The circuit breaker prevents repeated calls during a provider
failure window. In multi-instance deployments, concurrency admission is per application
instance; use a shared distributed limiter if a strict cluster-wide ceiling is required.

## Database rollout

Flyway is disabled in the current application configuration. Before deploying this change,
review and manually apply
`src/main/resources/db/manual/V20261222_01__content_generation_runs.sql` to the target
database. Back up the database first. Do not enable the LLM until the table exists and the
provider configuration has been validated in staging.

## Test and rollout checklist

1. Run `./mvnw -Dtest='*Content*Generation*Test,*ContentEvidenceValidatorTest,*ContentEditorialEvaluationServiceTest' test`.
2. Run `./mvnw spotless:check verify`.
3. Keep `CONTENT_LLM_ENABLED=false` in production until a controlled staging sample passes.
4. Compare deterministic and generated drafts for evidence preservation, editorial score,
   latency and configured cost.
5. Verify failed calls produce a persisted run and deterministic fallback.
6. Keep human approval mandatory before publication.
