package com.h2football.module.masterdata.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.repository.LeagueRepository;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.masterdata.domain.repository.TeamRepository;
import com.h2football.module.provider.standardization.ProviderDataStandardizer;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class MasterDataImportApplicationService {
  private static final Pattern SEASON_RANGE =
      Pattern.compile("(?<!\\d)(\\d{2}|\\d{4})\\s*[/\\-]\\s*(\\d{2}|\\d{4})(?!\\d)");
  private static final Pattern SEASON_YEAR = Pattern.compile("(?<!\\d)(\\d{2}|\\d{4})(?!\\d)");

  private final LeagueRepository leagues;
  private final TeamRepository teams;
  private final SeasonRepository seasons;
  private final ExternalIdentityService identities;

  public MasterDataImportApplicationService(
      LeagueRepository leagues,
      TeamRepository teams,
      SeasonRepository seasons,
      ExternalIdentityService identities) {
    this.leagues = leagues;
    this.teams = teams;
    this.seasons = seasons;
    this.identities = identities;
  }

  public League importLeague(Provider provider, String externalId, String code, String name) {
    return importLeague(provider, externalId, code, name, null, null);
  }

  public League importLeague(
      Provider provider, String externalId, String code, String name, String slug, String logoUrl) {
    String sourceId = normalize(externalId, "externalId");
    String normalizedCode = normalize(code, "code").toUpperCase(Locale.ROOT);
    String leagueName = ProviderDataStandardizer.leagueName(normalize(name, "name"));
    Long canonicalId =
        identities.findCanonicalId(ResourceType.LEAGUE, provider, sourceId).orElse(null);
    if (canonicalId != null) {
      League existing =
          leagues
              .findById(canonicalId)
              .orElseThrow(
                  () ->
                      new IllegalStateException(
                          "League identity references missing canonical ID " + canonicalId));
      updateLeagueProfile(existing, leagueName, slug, logoUrl);
      return existing;
    }

    List<League> candidates =
        leagues.findAll().stream()
            .filter(
                item ->
                    ProviderDataStandardizer.leagueMatchKey(item.getName())
                        .equals(ProviderDataStandardizer.leagueMatchKey(leagueName)))
            .toList();
    if (candidates.size() > 1) {
      throw new IllegalStateException(
          "Ambiguous canonical league identity for provider " + provider + ": " + leagueName);
    }
    League league;
    if (candidates.size() == 1) {
      league = candidates.get(0);
    } else {
      League existingByCode = leagues.findByCode(normalizedCode).orElse(null);
      if (existingByCode != null
          && !ProviderDataStandardizer.leagueMatchKey(existingByCode.getName())
              .equals(ProviderDataStandardizer.leagueMatchKey(leagueName))) {
        throw new IllegalStateException(
            "League code "
                + normalizedCode
                + " is already assigned to a different canonical league");
      }
      league =
          existingByCode != null
              ? existingByCode
              : leagues.save(new League(normalizedCode, leagueName));
    }
    updateLeagueProfile(league, leagueName, slug, logoUrl);
    identities.register(ResourceType.LEAGUE, provider, sourceId, league.getId());
    return league;
  }

  @Transactional(readOnly = true)
  public java.util.Optional<League> findLeagueById(Long leagueId) {
    if (leagueId == null || leagueId <= 0) {
      throw new IllegalArgumentException("leagueId must be positive");
    }
    return leagues.findById(leagueId);
  }

  @Transactional(readOnly = true)
  public List<Season> findCurrentSeasons() {
    return seasons.findAllByCurrentTrueAndLeague_ActiveTrueOrderByLeague_NameAscStartDateDesc();
  }

  public Season importSeason(
      Provider provider, League league, String externalId, String seasonCode, String displayName) {
    return importSeason(provider, league, externalId, seasonCode, displayName, null);
  }

  public Season importSeason(
      Provider provider,
      League league,
      String externalId,
      String seasonCode,
      String displayName,
      Boolean current) {
    if (league == null || league.getId() == null) {
      throw new IllegalArgumentException("A persisted league is required");
    }
    String sourceId = normalize(externalId, "externalId");
    String label = displayName == null ? "" : displayName.trim();
    Long canonicalId = identities.findCanonicalId(ResourceType.SEASON, provider, sourceId).orElse(null);
    if (canonicalId != null) {
      Season existing =
          seasons
              .findById(canonicalId)
              .orElseThrow(
                  () ->
                      new IllegalStateException(
                          "Season identity references missing canonical ID " + canonicalId));
      validateSeasonLeague(existing, league, sourceId);
      existing.updateProfile(label);
      existing.updateLifecycle(null, current);
      return existing;
    }

    String code = deriveSeasonCode(seasonCode, label);
    List<Season> matches =
        seasons.findAllByLeagueIdOrderByStartDateDesc(league.getId()).stream()
            .filter(season -> season.getSeasonCode().equals(code))
            .toList();
    if (matches.size() > 1) {
      throw new IllegalStateException("Ambiguous canonical season code " + code);
    }
    if (!matches.isEmpty()) {
      Season existing = matches.get(0);
      existing.updateProfile(label);
      existing.updateLifecycle(null, current);
      identities.register(ResourceType.SEASON, provider, sourceId, existing.getId());
      return existing;
    }

    LocalDate start;
    LocalDate end;
    Matcher range = SEASON_RANGE.matcher(code);
    if (range.matches()) {
      int first = Integer.parseInt(range.group(1));
      int last = Integer.parseInt(range.group(2));
      start = LocalDate.of(first, 7, 1);
      end = LocalDate.of(last, 6, 30);
    } else {
      int year = Integer.parseInt(code);
      start = LocalDate.of(year, 1, 1);
      end = LocalDate.of(year, 12, 31);
    }

    Season created = new Season(league, code, label.isBlank() ? code : label, start, end);
    created.updateProfile(label);
    created.updateLifecycle(null, current);
    created = seasons.save(created);
    identities.register(ResourceType.SEASON, provider, sourceId, created.getId());
    return created;
  }

  private static void updateLeagueProfile(
      League league, String normalizedName, String slug, String logoUrl) {
    league.updateProfile(
        normalizedName,
        null,
        normalizedName,
        slug,
        logoUrl,
        null,
        null,
        null);
  }

  private static void validateSeasonLeague(Season season, League league, String externalId) {
    if (season.getLeague() == null || !season.getLeague().getId().equals(league.getId())) {
      throw new IllegalStateException(
          "SofaScore season identity "
              + externalId
              + " is mapped to a different canonical league");
    }
  }

  private static String deriveSeasonCode(String seasonCode, String label) {
    String rangeCode = normalizeSeasonRange(label);
    if (rangeCode == null) {
      rangeCode = normalizeSeasonRange(seasonCode);
    }
    if (rangeCode != null) {
      return rangeCode;
    }

    Integer year = parseSingleYear(seasonCode);
    if (year == null) {
      Matcher matcher = SEASON_YEAR.matcher(label);
      if (matcher.find()) {
        year = parseYear(matcher.group(1));
      }
    }
    if (year != null) {
      return String.valueOf(year);
    }

    throw new IllegalArgumentException("Cannot derive season code from label: " + label);
  }

  private static String normalizeSeasonRange(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    Matcher matcher = SEASON_RANGE.matcher(value);
    if (!matcher.find()) {
      return null;
    }

    int startYear = parseYear(matcher.group(1));
    int endYear = parseYear(matcher.group(2));
    if (endYear < startYear || endYear - startYear > 1) {
      throw new IllegalArgumentException(
          "Invalid season year range: " + matcher.group(1) + "/" + matcher.group(2));
    }
    return String.format(Locale.ROOT, "%04d/%04d", startYear, endYear);
  }

  private static Integer parseSingleYear(String value) {
    if (value == null || !value.trim().matches("\\d{2}|\\d{4}")) {
      return null;
    }
    return parseYear(value.trim());
  }

  private static int parseYear(String value) {
    if (value.length() == 4) {
      return Integer.parseInt(value);
    }
    int shortYear = Integer.parseInt(value);
    return shortYear <= 49 ? 2000 + shortYear : 1900 + shortYear;
  }

  public Team importTeam(Provider provider, String externalId, String name) {
    return importTeam(provider, externalId, name, null, null, null);
  }

  public Team importTeam(
      Provider provider,
      String externalId,
      String name,
      String shortName,
      String slug,
      String logoUrl) {
    String sourceId = normalize(externalId, "externalId");
    String teamName = ProviderDataStandardizer.teamName(normalize(name, "name"));
    Long canonicalId = identities.findCanonicalId(ResourceType.TEAM, provider, sourceId).orElse(null);
    if (canonicalId != null) {
      Team existing =
          teams.findById(canonicalId)
              .orElseThrow(
                  () ->
                      new IllegalStateException(
                          "Team identity references missing canonical ID " + canonicalId));
      updateTeamProfile(existing, teamName, shortName, slug, logoUrl);
      return existing;
    }

    List<Team> candidates =
        teams.findAll().stream()
            .filter(
                item ->
                    ProviderDataStandardizer.teamMatchKey(item.getName())
                        .equals(ProviderDataStandardizer.teamMatchKey(teamName)))
            .toList();
    if (candidates.size() > 1) {
      throw new IllegalStateException(
          "Ambiguous canonical team identity for provider " + provider + ": " + teamName);
    }
    Team team = candidates.size() == 1 ? candidates.get(0) : teams.save(new Team(teamName));
    updateTeamProfile(team, teamName, shortName, slug, logoUrl);
    identities.register(ResourceType.TEAM, provider, sourceId, team.getId());
    return team;
  }

  private static void updateTeamProfile(
      Team team, String normalizedName, String shortName, String slug, String logoUrl) {
    team.updateProfile(
        normalizedName,
        null,
        shortName,
        normalizedName,
        slug,
        null,
        logoUrl,
        null,
        null,
        null,
        null);
  }

  private String normalize(String value, String field) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(field + " must not be blank");
    }
    return value.trim();
  }
}
