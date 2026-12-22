# LLM Content Generation Engine

## Purpose

The Content module can optionally use an OpenAI Chat Completions-compatible endpoint to
rewrite the deterministic match-preview draft into editorial copy. The deterministic
generator remains the default and fallback. The provider is disabled unless
`CONTENT_LLM_ENABLED=true`.

## Configuration

| Environment variable | Default | Description |
|---|---|---|
| `CONTENT_LLM_ENABLED` | `false` | Explicitly enables the external generation provider |
| `CONTENT_LLM_BASE_URL` | `https://api.openai.com/v1` | API base URL; endpoint path `/chat/completions` is appended |
| `CONTENT_LLM_API_KEY` | empty | Secret API key; inject through environment/secret manager |
| `CONTENT_LLM_MODEL` | empty | Model identifier required when enabled |
| `CONTENT_LLM_PROVIDER_NAME` | `openai-compatible` | Provider label used in structured logs |
| `CONTENT_LLM_TIMEOUT_MILLIS` | `20000` | Maximum wait for one generation request |
| `CONTENT_LLM_MAX_TOKENS` | `1800` | Completion token ceiling |

Do not commit API keys or put them in application configuration files. Configure the
secret in the deployment environment. The provider validates endpoint, key, model and
positive limits at startup when enabled. Successful response token usage is emitted in
structured application logs when the provider returns token counts. Monetary cost is not
estimated because pricing differs by provider, model and account agreement.

## Data and quality boundaries

1. The prompt is assembled from the persisted analytics snapshot, deterministic baseline,
   and the draft's evidence records. It does not fetch new football facts.
2. The model is asked to return JSON containing only `title` and `body`.
3. The application checks that the generated copy preserves the exact rendered values
   required by every evidence claim using the existing `ContentDraftQualityService`.
4. If the completion is malformed, empty, times out, fails remotely, or fails evidence
   validation, the deterministic draft is retained.
5. Insufficient-data analytics never invoke the provider and remain blocked.
6. Human review and approval remain mandatory before publication.

The LLM is an editorial transformation layer, not an analytics engine. It must not invent
xG, probabilities, MAI, form values, match history or other unsupported claims.

## Operational rollout

Start with the provider disabled. Configure a staging key and a low-cost model, then
generate a controlled sample of drafts. Compare factual preservation, Vietnamese
readability, latency and provider cost against deterministic drafts before enabling
production traffic. Keep the fallback enabled and monitor warnings for generation or
evidence-validation failures.
