package com.h2football.module.ingestion.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.application.MasterDataImportApplicationService;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScoreLeagueSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreSeasonSnapshot;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SofaScoreMasterDataIngestionService {
  private static final Provider PROVIDER = Provider.SOFASCORE;
  private static final Pattern SEASON_RANGE =
      Pattern.compile("(20\\d{2})\\s*[/\\-]\\s*(20\\d{2}|\\d{2})");
  private final SofaScoreMasterDataProvider provider;
  private final MasterDataImportApplicationService masterData;
  private final SeasonRepository seasons;
  private final ExternalIdentityService identities;

  public SofaScoreMasterDataIngestionService(
      SofaScoreMasterDataProvider provider,
      MasterDataImportApplicationService masterData,
      SeasonRepository seasons,
      ExternalIdentityService identities) {
    this.provider = provider;
    this.masterData = masterData;
    this.seasons = seasons;
    this.identities = identities;
  }

  @Transactional
  public LeagueSyncResult syncLeagues(List<Long> selectedTournamentIds) {
    List<SofaScoreLeagueSnapshot> snapshots = provider.fetchLeagues(selectedTournamentIds);
    List<DiscoveredLeague> discovered = new ArrayList<>();
    int discoveredSeasons = 0, importedSeasons = 0, skippedSeasons = 0;
    for (SofaScoreLeagueSnapshot snapshot : snapshots) {
      League league =
          masterData.importLeague(PROVIDER, snapshot.externalId(),
              "SOFASCORE_" + snapshot.externalId(), snapshot.name());
      discoveredSeasons += snapshot.seasons().size();
      List<DiscoveredSeason> seasonResults = new ArrayList<>();
      for (SofaScoreSeasonSnapshot season : snapshot.seasons()) {
        seasonResults.add(new DiscoveredSeason(
            season.externalId(), season.seasonCode(), season.displayName(), season.current()));
        if (importSeason(league, season)) importedSeasons++;
        else skippedSeasons++;
      }
      discovered.add(new DiscoveredLeague(snapshot.externalId(), snapshot.name(), List.copyOf(seasonResults)));
    }
    return new LeagueSyncResult(snapshots.size(), snapshots.size(), 0, discoveredSeasons,
        skippedSeasons, importedSeasons, List.copyOf(discovered), List.of());
  }

  private boolean importSeason(League league, SofaScoreSeasonSnapshot source) {
    if (source.externalId() == null || source.externalId().isBlank()) return false;
    var mapped = identities.findCanonicalId(ResourceType.SEASON, PROVIDER, source.externalId());
    if (mapped.isPresent()) {
      if (seasons.findById(mapped.get()).isEmpty()) {
        throw new IllegalStateException("SofaScore season identity points to missing canonical season " + mapped.get());
      }
      return false;
    }
    String code = normalizeSeasonCode(source);
    Season existing = seasons.findAllByLeagueIdOrderByStartDateDesc(league.getId()).stream()
        .filter(item -> item.getSeasonCode().equals(code)).findFirst().orElse(null);
    if (existing != null) {
      identities.register(ResourceType.SEASON, PROVIDER, source.externalId(), existing.getId());
      return false;
    }
    SeasonDates dates = datesFor(code);
    Season season = seasons.save(new Season(league, code,
        source.displayName() == null || source.displayName().isBlank() ? code : source.displayName().trim(),
        dates.start(), dates.end()));
    identities.register(ResourceType.SEASON, PROVIDER, source.externalId(), season.getId());
    return true;
  }

  private String normalizeSeasonCode(SofaScoreSeasonSnapshot source) {
    String label = source.displayName() == null ? "" : source.displayName().trim();
    Matcher matcher = SEASON_RANGE.matcher(label);
    if (matcher.find()) {
      String end = matcher.group(2);
      if (end.length() == 2) end = "20" + end;
      return matcher.group(1) + "/" + end;
    }
    String code = source.seasonCode();
    if (code != null && code.matches("20\\d{2}")) return code;
    if (label.matches("20\\d{2}")) return label;
    throw new IllegalArgumentException("Cannot derive season code from SofaScore label: " + label);
  }

  private SeasonDates datesFor(String code) {
    Matcher matcher = SEASON_RANGE.matcher(code);
    if (matcher.matches()) {
      int startYear = Integer.parseInt(matcher.group(1));
      int endYear = Integer.parseInt(matcher.group(2));
      if (endYear < startYear || endYear - startYear > 1) {
        throw new IllegalArgumentException("Invalid season year range: " + code);
      }
      return new SeasonDates(LocalDate.of(startYear, 7, 1), LocalDate.of(endYear, 6, 30));
    }
    int year = Integer.parseInt(code);
    return new SeasonDates(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
  }

  public TeamSyncResult syncTeams(long tournamentId, long seasonId) {
    if (tournamentId <= 0 || seasonId <= 0) throw new IllegalArgumentException("IDs must be positive");
    var snapshots = provider.fetchTeams(tournamentId, seasonId);
    for (var snapshot : snapshots) {
      masterData.importTeam(PROVIDER, snapshot.externalId(), snapshot.name());
    }
    return new TeamSyncResult(snapshots.size(), snapshots.size(), 0, List.of());
  }

  private record SeasonDates(LocalDate start, LocalDate end) {}
  public record DiscoveredSeason(String externalId, String seasonCode, String displayName, boolean current) {}
  public record DiscoveredLeague(String externalId, String name, List<DiscoveredSeason> seasons) {}
  public record LeagueSyncResult(int discoveredLeagues, int importedLeagues, int skippedLeagues,
      int discoveredSeasons, int skippedSeasons, int importedSeasons,
      List<DiscoveredLeague> leagues, List<String> warnings) {}
  public record TeamSyncResult(int discoveredTeams, int importedTeams, int skippedTeams, List<String> warnings) {}
}
