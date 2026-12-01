# SofaScore master-data ingestion

## Scope

The SofaScore ingestion flow supports:
- Discovering the regional football tournament catalogue and its seasons.
- Importing leagues and seasons through canonical master-data services.
- Discovering teams from tournament-season standings.
- Falling back to tournament-season event participants when standings are unavailable.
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

`POST /api/v1/ingestion/sofascore/teams/sync?tournamentId=17&seasonId=52186`

Standings are the primary team source. When no valid team can be mapped from standings, the provider traverses the `last` and `next` event windows and extracts home/away participants. Event fallback stops at the first empty page and has a 500-page safety limit per window.

### Synchronize teams for the current season of every league

`POST /api/v1/ingestion/sofascore/teams/current-seasons/sync`

The operation reads the complete configured regional tournament catalogue, selects the season marked
as current by SofaScore for each league, imports the league and season identities, then discovers and
imports its teams. Standings are used first, with the existing event-participant fallback for
competitions without standings.

The response contains league-level team counts and warnings. A league is skipped when SofaScore
does not identify exactly one current season or when that league's synchronization fails. The
operation is idempotent through the existing provider-scoped external identity mappings.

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

Canonical records are reused by their natural key when possible. A unique `external_identities` row links the provider resource ID to its canonical ID. Re-running imports therefore reuses existing mappings rather than creating duplicate canonical records.

## Current limitations

- Team fallback is used only when standings yield no valid teams; partial standings remain the primary source.
- Season start/end dates are not fabricated from SofaScore season labels. The canonical season must already exist.
- Event traversal is bounded to 500 pages per window.
