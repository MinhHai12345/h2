# SofaScore master-data ingestion

## Scope

The SofaScore ingestion flow supports:
- Discovering the regional football tournament catalogue and its seasons.
- Importing leagues and seasons through canonical master-data services.
- Discovering teams from tournament-season standings.
- Falling back to tournament-season event participants when standings are unavailable.
- Storing provider-to-canonical identities so repeated imports reuse the same canonical records.
- Persisting SofaScore tournament slugs required to construct tournament-season page URLs.

Country metadata in SofaScore responses is ignored while Country is outside the canonical domain model. The configured catalogue region remains a provider endpoint parameter, not a canonical Country entity.

The provider module owns Playwright, page specifications, transport DTOs and mapping. It never writes canonical repositories. The ingestion application service coordinates provider reads and calls the public master-data import application service.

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

Omit the body or send an empty list to use the complete regional catalogue. The operation imports league records and discovered season metadata. For each SofaScore league mapping it also stores the provider's tournament `slug` and `category.slug` in `external_identities`. Missing slug values do not erase previously stored metadata.

### Resolve a tournament-season page URL

`GET /api/v1/ingestion/sofascore/leagues/{leagueId}/seasons/{seasonId}/page-url`

The path parameters are canonical H2 League and Season IDs. The endpoint resolves the corresponding SofaScore external identities and returns a page URL using the stored tournament slug, category slug, tournament ID and season ID.

Example response:

```json
{
  "leagueId": 1,
  "seasonId": 10,
  "url": "https://www.sofascore.com/football/tournament/england/premier-league/17#id:96668"
}
```

### Synchronize season standings

`POST /api/v1/ingestion/sofascore/standings/sync?tournamentId=17&sofaSeasonId=96668`

The SofaScore season ID is resolved to an existing canonical Season through `ExternalIdentity`. The canonical season's league mapping must match the supplied tournament ID and contain the stored SofaScore `category_slug` and `slug`. The ingestion client opens the tournament page:

`https://www.sofascore.com/football/tournament/{categorySlug}/{tournamentSlug}/{tournamentId}#id:{seasonId}`

It captures the `/api/v1/unique-tournament/{tournamentId}/season/{seasonId}/standings/total` response, imports participating teams through the canonical master-data import service, and atomically replaces the stored SofaScore standings for the affected season and table type.

Rows persist position, matches played, wins, draws, losses, goals for, goals against, calculated goal difference, points and promotion metadata. Repeated synchronization reuses canonical teams and replaces the corresponding standings rows. Empty or invalid provider responses are rejected without deleting existing standings.

The same slug-aware tournament page is used when synchronizing teams from standings. League synchronization must therefore run first so the provider slug metadata is available.

### Synchronize teams

`POST /api/v1/ingestion/sofascore/teams/sync?tournamentId=17&seasonId=96668`

Standings are the primary team source. When no valid team can be mapped from standings, the provider traverses the `last` and `next` event windows and extracts home/away participants. Event fallback stops at the first empty page and has a 500-page safety limit per window.

### Synchronize teams and players using database league/season records

`POST /api/v1/ingestion/sofascore/database/teams-players/sync`

The database is the source of truth for the leagues and seasons to process. The operation loads existing seasons (including their league), resolves the SofaScore tournament and season IDs through the existing provider-scoped external identity mappings, and calls the SofaScore standings endpoint for each mapped tournament-season pair. It does not fetch the league catalogue or create league or season records.

Discovered teams are imported through the canonical master-data import service. After all seasons have been processed, each unique mapped SofaScore team ID is used once to fetch its team roster; player profiles are upserted using their SofaScore identities. A season without either required SofaScore mapping is skipped and reported in warnings. Team roster endpoints return the provider's available/current roster and are not season-specific.

The response includes per-season team counts, unique teams processed, roster requests, imported player profile counts, and warnings.

### Synchronize a team's player roster

`POST /api/v1/ingestion/sofascore/teams/players/sync?teamId=17`

The team must already have a canonical mapping from the teams synchronization endpoint. The operation fetches the current SofaScore roster and upserts player profiles using provider-scoped external identities. Repeated calls update existing canonical player profiles rather than creating duplicate players.

### Synchronize all matches for a tournament season

`POST /api/v1/ingestion/sofascore/seasons/matches/sync?tournamentId=17&sofaSeasonId=52186&canonicalSeasonId=42`

This operation:
1. Imports teams from standings, using event participants as a fallback when standings are unavailable.
2. Traverses both event windows from page zero until an empty page is returned.
3. Upserts discovered events into the supplied canonical season.
4. Synchronizes match statistics, lineups, incidents and player match statistics for the discovered unique events.
5. Returns per-window counts, unique event identifiers, detail-stream results and warnings.

The canonical season must already exist and belong to the league mapped to the supplied SofaScore tournament. A page-limit warning means traversal may be incomplete and must be investigated.

Event-level detail endpoints are also available independently:
- `POST /api/v1/ingestion/sofascore/matches/statistics/sync?eventId=...`
- `POST /api/v1/ingestion/sofascore/matches/lineups/sync?eventId=...`
- `POST /api/v1/ingestion/sofascore/matches/incidents/sync?eventId=...`
- `POST /api/v1/ingestion/sofascore/matches/player-statistics/sync?eventId=...`

## Browser-first API execution

Every SofaScore API request follows a strict browser-first sequence on the single managed Playwright Page:

1. Resolve a `SofaScorePageSpec` for the resource being ingested.
2. Validate that the requested API endpoint is explicitly allowed by the page specification.
3. Acquire the shared browser lock and navigate to the canonical SofaScore page.
4. Wait for the browser `load` event and confirm `document.readyState=complete`.
5. Execute authenticated `fetch()` from the same page context (`credentials: include`) without releasing the lock.
6. Read the complete response body, then release the lock and deserialize the captured JSON.

Page navigation and API fetch execute inside one synchronized session operation: the browser lock is acquired before navigation and released only after the API response body has been read. This prevents concurrent Quartz/manual ingestion jobs from navigating the shared Page between another job's page load and API request. Response deserialization then runs on the captured response body, independently of the mutable Page. The application still reuses one browser context and one managed Page; individual ingestion operations do not create or close browser resources.

### Page-to-endpoint mapping

| Resource | Page loaded before API fetch |
| --- | --- |
| Regional league catalogue | `/football` |
| Tournament seasons | Canonical tournament page using stored category and tournament slugs |
| Standings, rounds and season events | Canonical tournament page with season fragment |
| Match statistics, lineups and incidents | `/football/match/{eventId}` |
| Team roster | `/football/team/{teamId}` |

The REST ingestion endpoints remain the recommended manual execution path while validating selected competitions. Quartz scheduling remains opt-in until the manual synchronization flow is verified.

## Idempotency

Canonical records are reused by their natural key when possible. A unique `external_identities` row links the provider resource ID to its canonical ID. Re-running imports therefore reuses existing mappings rather than creating duplicate canonical records.

## Current limitations

- Team fallback is used only when standings yield no valid teams; partial standings remain the primary source.
- Season start/end dates are not fabricated from SofaScore season labels. The canonical season must already exist.
- Event traversal is bounded to 500 pages per window.


## Request resilience and session lifecycle

The shared browser session is manager-owned and is reused across ingestion jobs. A configurable idle timeout closes inactive managed sessions, and the next access initializes a fresh browser page. Shutdown closes the idle-cleanup executor, browser context and Playwright runtime.

SofaScore API retrieval now retries transient browser-fetch failures and HTTP `429` / `5xx` responses. Retry attempts use bounded exponential backoff; non-transient `4xx` responses are returned to the caller immediately, and JSON deserialization errors are not retried. Defaults are three attempts, 500 ms initial backoff and 5,000 ms maximum backoff.

Configuration keys:

| Property | Environment variable | Default |
| --- | --- | ---: |
| `app.providers.sofascore.request-max-attempts` | `SOFASCORE_REQUEST_MAX_ATTEMPTS` | 3 |
| `app.providers.sofascore.request-retry-backoff-millis` | `SOFASCORE_REQUEST_RETRY_BACKOFF_MILLIS` | 500 |
| `app.providers.sofascore.request-retry-max-backoff-millis` | `SOFASCORE_REQUEST_RETRY_MAX_BACKOFF_MILLIS` | 5000 |

Set maximum attempts to `1` to disable retries. Backoff values can be set to `0` in controlled test environments.


## Provider observability and circuit breaker

SofaScore transport health is exposed through Micrometer metrics and the existing Spring Boot Actuator `/actuator/metrics` endpoint. Metrics intentionally avoid tagging the full endpoint URL because event, team and season identifiers would create unbounded metric cardinality.

| Metric | Tags | Meaning |
| --- | --- | --- |
| `h2.sofascore.requests` | `provider`, `outcome` | Completed provider responses: `success`, `failure`, or `client_error` |
| `h2.sofascore.retries` | `provider` | Additional transport attempts after a retryable response or browser failure |
| `h2.sofascore.request.duration` | `provider` | Duration of a complete request including retries |
| `h2.sofascore.circuit.state` | `provider` | Gauge: 0 closed, 1 open, 2 half-open |

The circuit opens after five consecutive provider transport failures by default. While open, new requests fail fast. After the configured cooldown, one request is allowed as a half-open probe; a successful response (including a reachable client-error response) closes the circuit, while another transport failure reopens it. HTTP `429` and `5xx` responses count as provider failures; ordinary `4xx` responses do not.

Additional configuration:

| Property | Environment variable | Default |
| --- | --- | ---: |
| `app.providers.sofascore.circuit-breaker-failure-threshold` | `SOFASCORE_CIRCUIT_BREAKER_FAILURE_THRESHOLD` | 5 |
| `app.providers.sofascore.circuit-breaker-open-duration-millis` | `SOFASCORE_CIRCUIT_BREAKER_OPEN_DURATION_MILLIS` | 30000 |

The existing Actuator exposure includes `metrics`; examples:
- `GET /actuator/metrics/h2.sofascore.requests`
- `GET /actuator/metrics/h2.sofascore.retries`
- `GET /actuator/metrics/h2.sofascore.request.duration`
- `GET /actuator/metrics/h2.sofascore.circuit.state`
