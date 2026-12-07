# H2 MVP — Fastest End-to-End Delivery Plan

- Date: 2026-12-07
- Repository: `MinhHai12345/h2`
- Baseline: `main` at `57c26003116bb8178c56f0aaa20217cfa3207db7`
- Product objective: turn canonical football data into evidence-backed match previews and publish approved posts to one social channel.
- Delivery principle: reuse the mature MMO workflow/product ideas selectively; do not port MMO architecture or duplicate capabilities already implemented in H2.

## 1. MVP definition

The MVP is complete when an operator can:

1. Synchronize a configured competition and current season from SofaScore.
2. Persist canonical teams, fixtures, match results and available match observations idempotently.
3. Calculate and retrieve pre-match analytics for eligible upcoming matches.
4. Generate an evidence-backed editorial draft from persisted analytics.
5. Review and approve the draft.
6. Publish the approved draft to one Telegram channel.
7. Inspect publication status and delivery attempts, and safely reconcile ambiguous delivery outcomes.

The MVP is not complete merely because ingestion or analytics APIs return data. The end-to-end value is a trustworthy post that can be traced back to a match, model version and source observations.

## 2. What to reuse from MMO

Reuse the product patterns, not the legacy codebase wholesale:

| MMO product idea | H2 implementation strategy |
|---|---|
| Centralized provider session | Keep H2 SofaScore browser/session manager as the single session owner |
| Sync master data separately from fixtures | Keep separate league/season/team sync and match-only sync use cases |
| Workflow orchestration | Reuse H2 workflow definitions, stages, checkpoints, leases and retry policies |
| Canonical entities + external identity | Keep H2 canonical model and provider identity mapping; never couple provider IDs to primary keys |
| Analytics before content | Use persisted H2 MatchAnalytics and model snapshots as the only source for generated facts |
| Content workflow | Add draft → review → approved lifecycle; preserve source references per claim |
| Social delivery | Start with Telegram only; isolate the platform adapter behind publication application service |
| Operations visibility | Reuse H2 operations APIs and workflow execution records; add only missing MVP monitoring |

Do not migrate MMO entities or database rows directly into H2. Migrate only verified business rules and data after mapping to H2 canonical contracts.

## 3. Current H2 capability baseline

### Already present — reuse, harden only where blocking

- Canonical league, season, team, player and provider identity model.
- SofaScore provider integration, browser session, URL construction and provider mapping.
- Master-data and current-season match ingestion.
- Match results, incidents, lineups, match statistics and player statistics ingestion.
- Workflow orchestration, scheduling, recovery and data-readiness checks.
- Match analytics: Poisson goal distribution, EMA form, xG, player impact and MAI.
- Prediction snapshots and model evaluation.
- Operations and cron-job management APIs.

### Missing for an end-to-end MVP

- Content draft persistence and generation from MatchAnalytics.
- Claim-level evidence links to source observations and model metadata.
- Human review/approval API or minimal review screen.
- Telegram publication adapter and durable delivery attempt history.
- Publication readiness gate and operator reconciliation for uncertain delivery.
- A single operator-facing path to run sync → analytics → draft → approve → publish.

Avoid rebuilding the existing ingestion, workflow and analytics modules as part of the MVP.

## 4. MVP scope — strict cuts

### In scope

- One provider initially: SofaScore.
- One or two configured competitions, one current season each.
- Upcoming fixtures and finished historical matches needed for features.
- Match preview content only.
- One content language initially (Vietnamese).
- One social destination initially (Telegram channel).
- Manual editorial approval before publication.
- One model version at a time, with the model version written into every draft.
- Manual operator-triggered recovery/reconciliation for ambiguous delivery.

### Explicitly out of scope until after MVP

- Facebook Page, Instagram, TikTok, YouTube and multi-channel publishing.
- Automatic publishing without editorial approval.
- LLM-generated unsupported claims or free-form statistics.
- Live in-play analysis, odds feeds or any wagering-related feature.
- Multi-provider consensus and provider failover.
- Complex content calendar, campaign management and audience analytics.
- Frontend redesign or broad architecture refactoring.
- Full migration of legacy MMO data.

## 5. Target end-to-end workflow

```mermaid
flowchart TD
    A[Configured league and current season] --> B[Sync master data]
    B --> C[Sync season fixtures and results]
    C --> D[Sync match observations]
    D --> E[Data readiness check]
    E -->|Ready| F[Build pre-match analytics]
    E -->|Not ready| X[Hold and report missing data]
    F --> G[Generate evidence-backed draft]
    G --> H[Editorial review]
    H -->|Changes requested| G
    H -->|Approved| I[Publication readiness gate]
    I -->|Blocked| X
    I -->|Ready| J[Publish to Telegram]
    J --> K[Record delivery attempt]
    K --> L[Monitor publication]
    L -->|Unknown outcome| M[Operator reconciliation]
```

Important rules:
- Analytics must use only information available before the target kickoff.
- Draft generation must never scrape providers or recalculate analytics.
- Every numeric claim must be rendered from persisted analytics and carry its model version and computed timestamp.
- Missing analytics must result in a blocked draft or explicit insufficient-data wording, never fabricated values.
- Only approved drafts with complete evidence can be published.
- Never automatically resend an ambiguous Telegram delivery. Reconcile first to avoid duplicate posts.

## 6. Implementation plan — shortest critical path

### MVP-0: Freeze scope and runtime baseline

Deliverables:
- This MVP definition.
- Confirm the configured competitions and Telegram destination through deployment configuration.
- Keep provider jobs disabled until credentials/browser prerequisites are configured.
- Keep the existing H2 database isolated from the legacy MMO database.

Exit criteria: scope and operational assumptions are agreed.

### MVP-1: Content Draft vertical slice

Build:
- `ContentDraft` persistence with match, provider, model version, analytics timestamp, status, title and body.
- `ContentDraftEvidence` (or an equivalent normalized evidence record) linking claims to analytics fields and source observation identifiers where available.
- Application service that loads an existing `MatchAnalytics` record and generates a deterministic Vietnamese match-preview draft.
- Idempotent generation key: match + provider + model version + template version.
- API to generate, list/read and request editorial changes.
- Unit tests for READY and INSUFFICIENT_DATA analytics, formatting, idempotency and missing values.

Do not add an LLM dependency in this step. A deterministic template is faster, testable and safe. Add LLM rewriting only after factual claims and evidence are immutable and validated.

Exit criteria: an operator can generate and inspect a draft for a match with persisted READY analytics.

### MVP-2: Editorial approval and readiness

Build:
- Draft states: `GENERATED`, `NEEDS_REVIEW`, `APPROVED`, `REJECTED`.
- Explicit approve/reject actions with reviewer and timestamp.
- Readiness service that blocks publication when analytics are insufficient, evidence is incomplete, content is empty, or the draft is not approved.
- Tests for every transition and blocker.

Exit criteria: only approved, evidence-complete drafts pass the readiness gate.

### MVP-3: Telegram-only publication

Build:
- Telegram adapter using Bot API through WebClient.
- Configuration for bot token and channel ID; never store credentials in source control or database.
- Publication record and append-only attempt history.
- Bounded retry only for known transient failures where delivery is known not to have happened.
- `DELIVERY_UNKNOWN` state for timeouts/ambiguous outcomes.
- Manual reconciliation action; no automatic resend for unknown delivery.
- Tests with mocked HTTP responses and timeout scenarios.

Exit criteria: one approved draft can be published and its outcome audited.

### MVP-4: Thin operator experience

Build only the screens/API views needed to operate:
- Upcoming fixtures with analytics readiness.
- Draft list and draft detail.
- Approve/reject.
- Publication state and attempt history.
- Manual retry for confirmed failures and reconciliation for unknown outcomes.

Prefer existing API patterns and a minimal Thymeleaf view if the repository already has a server-rendered UI convention. Do not start a SPA for the MVP.

Exit criteria: the operator can complete the entire workflow without direct database edits.

### MVP-5: Operational hardening and release

- Add MySQL integration tests for idempotency and unique constraints.
- Verify restart/recovery for workflow and publication workers.
- Add health metrics for ingestion freshness, analytics coverage, draft queue and publication outcomes.
- Configure secrets, backup, deployment and Telegram channel permissions.
- Run one competition end-to-end with manual approval before enabling scheduled execution.

Exit criteria: a repeatable end-to-end run with auditable data and no duplicate publication.

## 7. Suggested delivery order

| Order | Work item | Why now | MVP dependency |
|---:|---|---|---|
| 1 | Content Draft vertical slice | Unlocks visible product value using existing analytics | None beyond existing analytics |
| 2 | Editorial approval + readiness | Prevents unsupported content reaching users | Draft |
| 3 | Telegram publication + attempt history | Completes end-to-end distribution | Approval |
| 4 | Minimal operations view | Makes the workflow operable without DB access | Publication |
| 5 | Integration tests + deployment runbook | Makes first release repeatable | All previous |

Do not make a full Flyway migration rewrite the immediate critical path if it blocks the first vertical slice. However, before production release, create a reviewed baseline migration and switch schema ownership from Hibernate auto-update to Flyway. Never run the MVP against the legacy MMO schema.

## 8. MVP acceptance checklist

- [ ] One configured league and current season sync successfully.
- [ ] Re-running sync does not create duplicate teams, matches or observations.
- [ ] Upcoming match analytics are computed using pre-kickoff data only.
- [ ] Insufficient data is visible and does not produce fabricated probabilities.
- [ ] A draft can be generated from persisted analytics without calling SofaScore.
- [ ] Every numeric statement in a draft maps to a persisted analytics field and model version.
- [ ] Draft generation is idempotent for the same match/provider/model/template version.
- [ ] Draft must be explicitly approved.
- [ ] Publication readiness blocks incomplete or unapproved drafts.
- [ ] Telegram send result and attempt metadata are persisted.
- [ ] Ambiguous delivery is reconciled manually before any resend.
- [ ] Operator can see failures and publication history.
- [ ] Integration tests prove database idempotency and publication state transitions.

## 9. Decisions needed from product owner

These are the only product decisions that materially affect the first MVP:
1. Which one or two leagues should be enabled first?
2. Is Telegram the first and only MVP publishing destination?
3. Should MVP content be fully deterministic templates, or may an LLM rewrite text while being prohibited from adding facts?

Recommended defaults to minimize delivery time: one competition, Telegram only, deterministic Vietnamese templates, manual approval.

## 10. Next implementation task

Start with **MVP-1: Content Draft vertical slice**. This gives H2 its first user-visible output while reusing existing match, analytics and workflow contracts. Then add approval and Telegram delivery in small PRs.

This is intentionally a narrow vertical slice, not a redesign of H2 or a port of MMO.
