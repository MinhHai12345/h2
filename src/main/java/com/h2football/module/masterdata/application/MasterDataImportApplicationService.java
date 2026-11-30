package com.h2football.module.masterdata.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.repository.LeagueRepository;
import com.h2football.module.masterdata.domain.repository.TeamRepository;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.provider.standardization.ProviderDataStandardizer;
import java.util.List;
import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class MasterDataImportApplicationService {
  private final LeagueRepository leagues;
  private final TeamRepository teams;
  private final SeasonRepository seasons;
  private static final Pattern SEASON_RANGE = Pattern.compile("(20\\\\d{2})\\\\s*[/\\\\-]\\\\s*(20\\\\d{2}|\\\\d{2})");
  private final ExternalIdentityService identities;

  public MasterDataImportApplicationService(
      LeagueRepository leagues, SeasonRepository seasons, TeamRepository teams, ExternalIdentityService identities) {
    this.leagues = leagues;
    this.seasons = seasons;
    this.teams = teams;
    this.identities = identities;
  }

  public League importLeague(Provider provider, String externalId, String code, String name) {
    String sourceId = normalize(externalId, "externalId");
    String normalizedCode = normalize(code, "code").toUpperCase();
    String leagueName = ProviderDataStandardizer.leagueName(normalize(name, "name"));
    Long canonicalId = identities.findCanonicalId(ResourceType.LEAGUE, provider, sourceId).orElse(null);
    if (canonicalId != null) {
      return leagues.findById(canonicalId).orElseThrow(
          () -> new IllegalStateException("League identity references missing canonical ID " + canonicalId));
    }

    List<League> candidates = leagues.findAll().stream()
        .filter(item -> ProviderDataStandardizer.leagueMatchKey(item.getName())
            .equals(ProviderDataStandardizer.leagueMatchKey(leagueName)))
        .toList();
    if (candidates.size() > 1) {
      throw new IllegalStateException("Ambiguous canonical league identity for provider " + provider + ": " + leagueName);
    }
    League league;
    if (candidates.size() == 1) {
      league = candidates.get(0);
    } else {
      League existingByCode = leagues.findByCode(normalizedCode).orElse(null);
      league = existingByCode != null ? existingByCode
          : leagues.save(new League(normalizedCode, leagueName));
    }
    identities.register(ResourceType.LEAGUE, provider, sourceId, league.getId());
    return league;
  }

  public boolean importSeason(Provider provider, League league, String externalId,
      String seasonCode, String displayName) {
    if (league == null) throw new IllegalArgumentException("league must not be null");
    String sourceId = normalize(externalId, "externalId");
    var mapped = identities.findCanonicalId(ResourceType.SEASON, provider, sourceId);
    if (mapped.isPresent()) {
      seasons.findById(mapped.get()).orElseThrow(
          () -> new IllegalStateException("Season identity references missing canonical ID " + mapped.get()));
      return false;
    }

    String code = normalizeSeasonCode(seasonCode, displayName);
    Season existing = seasons.findAllByLeagueIdOrderByStartDateDesc(league.getId()).stream()
        .filter(item -> item.getSeasonCode().equals(code)).findFirst().orElse(null);
    if (existing != null) {
      identities.register(ResourceType.SEASON, provider, sourceId, existing.getId());
      return false;
    }

    SeasonDates dates = datesFor(code);
    Season season = seasons.save(new Season(league, code,
        displayName == null || displayName.isBlank() ? code : displayName.trim(),
        dates.start(), dates.end()));
    identities.register(ResourceType.SEASON, provider, sourceId, season.getId());
    return true;
  }

  private String normalizeSeasonCode(String seasonCode, String displayName) {
    String label = displayName == null ? "" : displayName.trim();
    Matcher matcher = SEASON_RANGE.matcher(label);
    if (matcher.find()) {
      String end = matcher.group(2);
      if (end.length() == 2) end = "20" + end;
      return matcher.group(1) + "/" + end;
    }
    String code = seasonCode == null ? "" : seasonCode.trim();
    if (code.matches("20\\d{2}")) return code;
    if (label.matches("20\\d{2}")) return label;
    throw new IllegalArgumentException("Cannot derive season code from label: " + label);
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

  private record SeasonDates(LocalDate start, LocalDate end) {}

  public Team importTeam(Provider provider, String externalId, String name) {
    String sourceId = normalize(externalId, "externalId");
    String teamName = ProviderDataStandardizer.teamName(normalize(name, "name"));
    Long canonicalId = identities.findCanonicalId(ResourceType.TEAM, provider, sourceId).orElse(null);
    if (canonicalId != null) {
      return teams.findById(canonicalId).orElseThrow(
          () -> new IllegalStateException("Team identity references missing canonical ID " + canonicalId));
    }

    List<Team> candidates = teams.findAll().stream()
        .filter(item -> ProviderDataStandardizer.teamMatchKey(item.getName())
            .equals(ProviderDataStandardizer.teamMatchKey(teamName)))
        .toList();
    if (candidates.size() > 1) {
      throw new IllegalStateException("Ambiguous canonical team identity for provider " + provider + ": " + teamName);
    }
    Team team = candidates.size() == 1 ? candidates.get(0) : teams.save(new Team(teamName));
    identities.register(ResourceType.TEAM, provider, sourceId, team.getId());
    return team;
  }

  private String normalize(String value, String field) {
    if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
    return value.trim();
  }
}
