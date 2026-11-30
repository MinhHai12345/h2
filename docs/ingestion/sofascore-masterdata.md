# SofaScore master-data ingestion

## Scope

The first SofaScore ingestion slice supports:
- Discovering the regional football tournament catalogue.
- Capturing season responses emitted by the same football page navigation.
- Importing leagues into canonical master data.
- Discovering teams from a selected tournament-season standings page.
- Importing teams and storing provider-to-canonical identities.

Country metadata in SofaScore responses is ignored while Country is temporarily outside the
canonical domain model. The configured catalogue region remains a provider endpoint parameter;
it is not a canonical Country entity.

The provider module owns Playwright, page specifications, response capture, transport DTOs and mapping. It never writes canonical repositories. The ingestion application service coordinates provider reads and calls the public master-data import application service.

## Configuration

Set these values in `.env`:

| Variable | Default | Purpose |
|---|---|---|
| `SOFASCORE_ENABLED` | `false` | Enable the browser provider |
| `SOFASCORE_WEB_URL` | `https://www.sofascore.com` | SofaScore web origin |
| `SOFASCORE_REGION` | `VN` | Two-letter catalogue region |
| `SOFASCORE_HEADLESS` | `true` | Run browser without a visible window |
| `SOFASCORE_BROWSER_CHANNEL` | `chrome` | Installed Chromium channel |
| `SOFASCORE_PROFILE_DIRECTORY` | `.runtime/sofascore-profile` | Persistent browser profile |
| `INGESTION_ADMIN_API_KEY` | empty | Required to authorize ingestion endpoints |

Install the Playwright browser runtime on the host before enabling the provider. The configured browser channel must exist on that host. Keep the profile directory private; it may contain browser session data.

## Operations API

All operations require the `X-Ingestion-Admin-Key` header.

### Synchronize leagues

`POST /api/v1/ingestion/sofascore/leagues/sync`

Optional request body:

```json
{
  "tournamentIds": [17, 8]
}
```

Omit the body or send an empty list to use the complete regional catalogue. This operation imports league records and creates identities unique by resource type, provider and external ID.

### Synchronize teams

`POST /api/v1/ingestion/sofascore/teams/sync?tournamentId=17&seasonId=52186`

Teams are discovered from standings. If a competition does not expose standings, this first slice reports no teams; event-based fallback is a subsequent extension.

### Synchronize all matches for a tournament season

`POST /api/v1/ingestion/sofascore/seasons/matches/sync?tournamentId=17&sofaSeasonId=52186&canonicalSeasonId=42`

This operation:
1. Imports teams from the selected SofaScore standings page.
2. Traverses both the `last` and `next` event windows, starting at page zero and stopping when a page is empty.
3. Upserts every discovered event into the supplied canonical season.
4. Returns per-window counts, unique event identifiers and warnings.

The canonical season must already exist and must belong to the league mapped to the supplied SofaScore tournament. This operation does not fabricate season dates. The traversal has a hard safety limit of 500 pages per window; a response with `pageLimitReached=true` must be investigated rather than treated as complete.

Match statistics, lineups, incidents and player match statistics remain available through their event-level synchronization endpoints. This season operation does not automatically request those detail endpoints, which can be expensive for large historical seasons.

## Quartz scheduling

Quartz follows the same separation used by MMO: the job is a thin adapter, while all ingestion work remains in `SofaScoreSeasonMatchIngestionService`. A startup initializer registers one job per configured tournament-season mapping. Jobs use `@DisallowConcurrentExecution`, run in UTC, and are refreshed when the application starts.

Scheduling is opt-in. Example configuration:

```yaml
app:
  ingestion:
    sofascore:
      job:
        enabled: true
        cron: "0 15 2 * * ?"
        seasons:
          - tournament-id: 17
            sofa-season-id: 52186
            canonical-season-id: 42
```

Environment variables `SOFASCORE_INGESTION_JOB_ENABLED` and `SOFASCORE_INGESTION_JOB_CRON` control activation and cadence. The season mapping list must be supplied in application configuration. The scheduler uses Quartz JDBC tables managed by Flyway, while the `cron_jobs` table is the application-facing job registry. Definitions and their season parameters survive restarts. The secured Cron Job Management API supports listing, pause, resume, stop, immediate start, schedule updates and deletion.

## Idempotency

Canonical records are reused by their natural key when possible:
- League: deterministic provider-scoped code and provider identity.
- Team: canonicalized name when no provider identity exists.

A unique `external_identities` row links the provider resource ID to its canonical ID. Re-running the same import reuses that mapping rather than creating another record.

## Season date integrity

SofaScore's tournament season catalogue supplies season ID, name/year and current status, but does not provide the actual competition start and end dates required by the canonical `Season` entity. The ingestion service therefore reports discovered seasons but deliberately does not fabricate dates or persist incomplete canonical seasons. A later match/event ingestion slice must establish reliable season boundaries before these seasons are imported.

## Current limitations

- Season-level synchronization can run as a Quartz cron job. Scheduling is disabled by default and requires explicit season identifiers in configuration.
- Team discovery currently uses standings only.
- Understat, football-data and football-data.uk providers are not enabled by this implementation.
- Maven tests and formatting are validated by the repository CI workflow.
