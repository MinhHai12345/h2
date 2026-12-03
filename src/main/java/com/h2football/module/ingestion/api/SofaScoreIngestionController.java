package com.h2football.module.ingestion.api;

import com.h2football.module.ingestion.application.SofaScoreDatabaseMasterDataIngestionService;
import com.h2football.module.ingestion.application.SofaScoreMasterDataIngestionService;
import com.h2football.module.ingestion.application.SofaScorePageUrlService;
import com.h2football.module.ingestion.application.SofaScoreMatchIncidentIngestionService;
import com.h2football.module.ingestion.application.SofaScoreMatchIngestionService;
import com.h2football.module.ingestion.application.SofaScoreMatchLineupIngestionService;
import com.h2football.module.ingestion.application.SofaScoreMatchStatisticsIngestionService;
import com.h2football.module.ingestion.application.SofaScorePlayerMatchStatisticsIngestionService;
import com.h2football.module.ingestion.application.SofaScoreSeasonMatchIngestionService;
import com.h2football.module.ingestion.application.SofaScoreCurrentSeasonMatchIngestionService;
import com.h2football.module.ingestion.application.SofaScoreCurrentSeasonMatchDetailIngestionService;
import com.h2football.module.ingestion.application.SofaScoreStandingsIngestionService;
import com.h2football.module.provider.sofascore.model.SofaScoreEventWindow;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ingestion/sofascore")
public class SofaScoreIngestionController {
  private final SofaScoreMasterDataIngestionService masterDataIngestion;
  private final SofaScoreDatabaseMasterDataIngestionService databaseMasterDataIngestion;
  private final SofaScorePageUrlService pageUrlService;
  private final SofaScoreStandingsIngestionService standingsIngestion;
  private final SofaScoreSeasonMatchIngestionService seasonMatchIngestion;
  private final SofaScoreCurrentSeasonMatchIngestionService currentSeasonMatchIngestion;
  private final SofaScoreCurrentSeasonMatchDetailIngestionService currentSeasonMatchDetailIngestion;
  private final SofaScoreMatchIngestionService matchIngestion;
  private final SofaScoreMatchStatisticsIngestionService statisticsIngestion;
  private final SofaScoreMatchLineupIngestionService lineupIngestion;
  private final SofaScoreMatchIncidentIngestionService incidentIngestion;
  private final SofaScorePlayerMatchStatisticsIngestionService playerStatisticsIngestion;

  public SofaScoreIngestionController(
      SofaScoreMasterDataIngestionService masterDataIngestion,
      SofaScoreSeasonMatchIngestionService seasonMatchIngestion,
      SofaScoreMatchIngestionService matchIngestion,
      SofaScoreMatchStatisticsIngestionService statisticsIngestion,
      SofaScoreMatchLineupIngestionService lineupIngestion,
      SofaScoreMatchIncidentIngestionService incidentIngestion,
      SofaScorePlayerMatchStatisticsIngestionService playerStatisticsIngestion,
      SofaScoreDatabaseMasterDataIngestionService databaseMasterDataIngestion,
      SofaScorePageUrlService pageUrlService,
      SofaScoreStandingsIngestionService standingsIngestion,
      SofaScoreCurrentSeasonMatchIngestionService currentSeasonMatchIngestion,
      SofaScoreCurrentSeasonMatchDetailIngestionService currentSeasonMatchDetailIngestion) {
    this.masterDataIngestion = masterDataIngestion;
    this.databaseMasterDataIngestion = databaseMasterDataIngestion;
    this.pageUrlService = pageUrlService;
    this.standingsIngestion = standingsIngestion;
    this.seasonMatchIngestion = seasonMatchIngestion;
    this.currentSeasonMatchIngestion = currentSeasonMatchIngestion;
    this.currentSeasonMatchDetailIngestion = currentSeasonMatchDetailIngestion;
    this.matchIngestion = matchIngestion;
    this.statisticsIngestion = statisticsIngestion;
    this.lineupIngestion = lineupIngestion;
    this.incidentIngestion = incidentIngestion;
    this.playerStatisticsIngestion = playerStatisticsIngestion;
  }

  @PostMapping("/leagues/sync")
  public ResponseEntity<?> syncLeagues(
      @RequestBody(required = false) LeagueSyncRequest request) {
    List<Long> ids = request == null ? List.of() : request.tournamentIds();
    return ResponseEntity.ok(masterDataIngestion.syncLeagues(ids));
  }

  @GetMapping("/leagues/{leagueId}/seasons/{seasonId}/page-url")
  public ResponseEntity<SofaScorePageUrlService.PageUrl> getTournamentSeasonPageUrl(
      @PathVariable Long leagueId, @PathVariable Long seasonId) {
    return ResponseEntity.ok(pageUrlService.buildTournamentSeasonPageUrl(leagueId, seasonId));
  }

  @PostMapping("/seasons/sync")
  public ResponseEntity<?> syncSeasons() {
    return ResponseEntity.ok(masterDataIngestion.syncSeasons());
  }

  @PostMapping("/database/teams-players/sync")
  public ResponseEntity<?> syncTeamsAndPlayersFromDatabase() {
    return ResponseEntity.ok(databaseMasterDataIngestion.sync());
  }

  @PostMapping("/teams/sync")
  public ResponseEntity<?> syncTeams() {
    return ResponseEntity.ok(masterDataIngestion.syncTeams());
  }

  @PostMapping("/standings/sync")
  public ResponseEntity<?> syncStandings(
      @RequestParam long tournamentId, @RequestParam long sofaSeasonId) {
    return ResponseEntity.ok(standingsIngestion.sync(tournamentId, sofaSeasonId));
  }

  @PostMapping("/seasons/matches/sync")
  public ResponseEntity<?> syncSeasonMatches(
      @RequestParam long tournamentId,
      @RequestParam long sofaSeasonId,
      @RequestParam long canonicalSeasonId) {
    return ResponseEntity.ok(
        seasonMatchIngestion.sync(tournamentId, sofaSeasonId, canonicalSeasonId));
  }

  @PostMapping("/matches/sync")
  public ResponseEntity<?> syncCurrentSeasonMatches() {
    return ResponseEntity.ok(currentSeasonMatchIngestion.sync());
  }

  @PostMapping("/matches/details/sync")
  public ResponseEntity<?> syncCurrentSeasonMatchDetails() {
    return ResponseEntity.ok(currentSeasonMatchDetailIngestion.sync());
  }

  @PostMapping("/matches/page/sync")
  public ResponseEntity<?> syncMatches(
      @RequestParam long tournamentId,
      @RequestParam long sofaSeasonId,
      @RequestParam long canonicalSeasonId,
      @RequestParam SofaScoreEventWindow window,
      @RequestParam(defaultValue = "0") int page) {
    return ResponseEntity.ok(
        matchIngestion.sync(tournamentId, sofaSeasonId, canonicalSeasonId, window, page));
  }

  @PostMapping("/matches/statistics/sync")
  public ResponseEntity<?> syncMatchStatistics(@RequestParam long eventId) {
    return ResponseEntity.ok(statisticsIngestion.sync(eventId));
  }

  @PostMapping("/matches/lineups/sync")
  public ResponseEntity<?> syncMatchLineups(@RequestParam long eventId) {
    return ResponseEntity.ok(lineupIngestion.sync(eventId));
  }

  @PostMapping("/matches/incidents/sync")
  public ResponseEntity<?> syncMatchIncidents(@RequestParam long eventId) {
    return ResponseEntity.ok(incidentIngestion.sync(eventId));
  }

  @PostMapping("/teams/players/sync")
  public ResponseEntity<?> syncTeamPlayers() {
    return ResponseEntity.ok(databaseMasterDataIngestion.sync());
  }

  @PostMapping("/matches/player-statistics/sync")
  public ResponseEntity<?> syncPlayerMatchStatistics(@RequestParam long eventId) {
    return ResponseEntity.ok(playerStatisticsIngestion.sync(eventId));
  }

  public record LeagueSyncRequest(List<Long> tournamentIds) {
    public LeagueSyncRequest {
      tournamentIds = tournamentIds == null ? List.of() : List.copyOf(tournamentIds);
    }
  }
}
