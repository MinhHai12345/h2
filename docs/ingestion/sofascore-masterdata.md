# SofaScore master-data ingestion

## Scope

The SofaScore ingestion flow supports:
- Discovering the regional football tournament catalogue and its seasons.
- Importing leagues and seasons through canonical master-data services.
- Discovering teams from tournament-season standings.
- Falling back to tournament-season event participants when standings are unavailable.
- Importing season standings (position, played, won, drawn, lost, goals for/against, goal difference, points and promotion metadata).
- Storing provider-to-canonical identities so repeated imports reuse the same canonical records.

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

Omit the body or send an empty list to use the complete regional catalogue. The operation imports league records and discovered season metadata.

### Synchronize teams

`POST /api/v1/ingestion/sofascore/teams/sync?tournamentId=17&seasonId=96668`

Standings are the primary team source. When no valid team can be mapped from standings, the provider traverses the `last` and `next` event windows and extracts home/away participants. Event fallback stops at the first empty page and has a 500-page safety limit per window.

### Synchronize season standings

`POST /api/v1/ingestion/sofascore/standings/sync?tournamentId=17&sofaSeasonId=96668`

The SofaScore season ID is resolved to an existing canonical Season through `ExternalIdentity`. The canonical season's league mapping must match the supplied tournament ID. The endpoint loads the page's `standings/total` response, imports participating teams through the canonical master-data import service, and atomically replaces the stored SofaScore standings for the affected season and table type.

Rows persist their position, matches played, wins, draws, losses, goals for, goals against, calculated goal difference, points and promotion metadata. The unique key is season + team + provider + table type + group name, so a repeated synchronization does not create duplicate rows. Empty provider responses are rejected without deleting existing standings.

For the supplied Premier League page, use tournament ID `17` and SofaScore season ID `96668`.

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

## API-first operation

The REST endpoints are the recommended execution path while ingestion is being validated. Quartz scheduling remains opt-in and should only be enabled after the manual synchronization flow has been verified against the selected competitions.

## Idempotency

Canonical records are reused by their natural key when possible. A unique `external_identities` row links the provider resource ID to its canonical ID. Re-running imports therefore reuses existing mappings rather than creating duplicate canonical records. Standings are replaced per season/provider/table type in one transaction.

## Current limitations

- The standings endpoint currently imports the `total` table; home and away splits are not yet synchronized.
- Team fallback is used only when standings yield no valid teams; partial standings remain the primary source.
- Season start/end dates are not fabricated from SofaScore season labels. The canonical season must already exist.
- Event traversal is bounded to 500 pages per window.
