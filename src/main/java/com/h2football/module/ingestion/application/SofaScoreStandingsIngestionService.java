package com.h2football.module.ingestion.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.application.MasterDataImportApplicationService;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.model.TeamSeasonStanding;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.masterdata.domain.repository.TeamSeasonStandingRepository;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScoreStandingSnapshot;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SofaScoreStandingsIngestionService {
  private static final Provider PROVIDER = Provider.SOFASCORE;

  private final ExternalIdentityService identities;
  private final SeasonRepository seasons;
  private final SofaScoreMasterDataProvider provider;
  private final MasterDataImportApplicationService masterData;
  private final TeamSeasonStandingRepository standings;

  public SofaScoreStandingsIngestionService(
      ExternalIdentityService identities,
      SeasonRepository seasons,
      SofaScoreMasterDataProvider provider,
      MasterDataImportApplicationService masterData,
      TeamSeasonStandingRepository standings) {
    this.identities = identities;
    this.seasons = seasons;
    this.provider = provider;
    this.masterData = masterData;
    this.standings = standings;
  }

  @Transactional
  public StandingsSyncResult sync(long tournamentId, long sofaSeasonId) {
    requirePositive(tournamentId, "tournamentId");
    requirePositive(sofaSeasonId, "sofaSeasonId");

    Long canonicalSeasonId =
        identities
            .findCanonicalId(ResourceType.SEASON, PROVIDER, Long.toString(sofaSeasonId))
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        "No canonical season mapping exists for SofaScore season " + sofaSeasonId));
    Season season =
        seasons
            .findById(canonicalSeasonId)
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        "SofaScore season mapping references missing canonical season "
                            + canonicalSeasonId));
    var leagueIdentity =
        identities
            .findIdentity(ResourceType.LEAGUE, PROVIDER, season.getLeague().getId())
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        "No SofaScore tournament mapping exists for canonical league "
                            + season.getLeague().getId()));
    if (!Long.toString(tournamentId).equals(leagueIdentity.getExternalId())) {
      throw new IllegalArgumentException(
          "SofaScore tournament "
              + tournamentId
              + " does not belong to canonical season "
              + canonicalSeasonId);
    }

    if (leagueIdentity.getSlug() == null || leagueIdentity.getCategorySlug() == null) {
      throw new IllegalStateException(
          "SofaScore league slug metadata is missing; synchronize leagues before standings");
    }

    List<SofaScoreStandingSnapshot> snapshots =
        provider.fetchStandings(
            tournamentId,
            sofaSeasonId,
            leagueIdentity.getCategorySlug(),
            leagueIdentity.getSlug());
    if (snapshots == null || snapshots.isEmpty()) {
      throw new IllegalStateException(
          "SofaScore returned no standing rows for tournament "
              + tournamentId
              + " and season "
              + sofaSeasonId);
    }

    Set<String> tableTypes = new LinkedHashSet<>();
    snapshots.forEach(snapshot -> tableTypes.add(snapshot.tableType()));
    List<TeamSeasonStanding> records = new ArrayList<>();
    Set<Long> canonicalTeamIds = new LinkedHashSet<>();
    for (String tableType : tableTypes) {
      standings.deleteAllBySeasonIdAndProviderAndTableType(
          canonicalSeasonId, PROVIDER, tableType);
    }
    for (SofaScoreStandingSnapshot snapshot : snapshots) {
      Team team =
          masterData.importTeam(
              PROVIDER, snapshot.externalTeamId(), snapshot.teamName());
      records.add(
          new TeamSeasonStanding(
              season,
              team,
              PROVIDER,
              snapshot.tableType(),
              snapshot.groupName(),
              snapshot.position(),
              snapshot.matchesPlayed(),
              snapshot.wins(),
              snapshot.draws(),
              snapshot.losses(),
              snapshot.goalsFor(),
              snapshot.goalsAgainst(),
              snapshot.points(),
              snapshot.promotion()));
      canonicalTeamIds.add(team.getId());
    }
    standings.saveAll(records);

    return new StandingsSyncResult(
        tournamentId,
        sofaSeasonId,
        canonicalSeasonId,
        snapshots.size(),
        canonicalTeamIds.size(),
        List.copyOf(tableTypes),
        snapshots.stream()
            .map(SofaScoreStandingSnapshot::groupName)
            .distinct()
            .toList());
  }

  private void requirePositive(long value, String field) {
    if (value <= 0) {
      throw new IllegalArgumentException(field + " must be positive");
    }
  }

  public record StandingsSyncResult(
      long tournamentId,
      long sofaSeasonId,
      Long canonicalSeasonId,
      int importedStandingRows,
      int uniqueTeams,
      List<String> tableTypes,
      List<String> groups) {}
}
