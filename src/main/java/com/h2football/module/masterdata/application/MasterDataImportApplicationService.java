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
import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.h2football.module.provider.standardization.ProviderDataStandardizer;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class MasterDataImportApplicationService {
  private static final Pattern SEASON_RANGE = Pattern.compile("(20\\\\d{2})\\\\s*[/\\\\-]\\\\s*(20\\\\d{2}|\\\\d{2})");
  private final LeagueRepository leagues;
  private final TeamRepository teams;
  private final SeasonRepository seasons;
  private final ExternalIdentityService identities;

  public MasterDataImportApplicationService(
      LeagueRepository leagues, TeamRepository teams, SeasonRepository seasons, ExternalIdentityService identities) {
    this.leagues = leagues;
    this.teams = teams;
    this.seasons = seasons;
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

  public Season importSeason(Provider provider, League league, String externalId, String seasonCode, String displayName) {
    String sourceId = normalize(externalId, "externalId");
    Long canonicalId = identities.findCanonicalId(ResourceType.SEASON, provider, sourceId).orElse(null);
    if (canonicalId != null) return seasons.findById(canonicalId).orElseThrow(
        () -> new IllegalStateException("Season identity references missing canonical ID " + canonicalId));
    String label = displayName == null ? "" : displayName.trim();
    Matcher matcher = SEASON_RANGE.matcher(label);
    String code;
    if (matcher.find()) {
      String end = matcher.group(2);
      if (end.length() == 2) end = "20" + end;
      code = matcher.group(1) + "/" + end;
    } else if (seasonCode != null && seasonCode.matches("20\\d{2}")) code = seasonCode;
    else if (label.matches("20\\d{2}")) code = label;
    else throw new IllegalArgumentException("Cannot derive season code from label: " + label);
    List<Season> matches = seasons.findAllByLeagueIdOrderByStartDateDesc(league.getId()).stream()
        .filter(s -> s.getSeasonCode().equals(code)).toList();
    if (matches.size() > 1) throw new IllegalStateException("Ambiguous canonical season code " + code);
    if (!matches.isEmpty()) {
      Season existing = matches.get(0);
      identities.register(ResourceType.SEASON, provider, sourceId, existing.getId());
      return existing;
    }
    LocalDate start, end;
    Matcher range = SEASON_RANGE.matcher(code);
    if (range.matches()) {
      int first = Integer.parseInt(range.group(1)), last = Integer.parseInt(range.group(2));
      if (last < first || last - first > 1) throw new IllegalArgumentException("Invalid season year range: " + code);
      start = LocalDate.of(first, 7, 1); end = LocalDate.of(last, 6, 30);
    } else {
      int year = Integer.parseInt(code); start = LocalDate.of(year, 1, 1); end = LocalDate.of(year, 12, 31);
    }
    Season created = seasons.save(new Season(league, code, label.isBlank() ? code : label, start, end));
    identities.register(ResourceType.SEASON, provider, sourceId, created.getId());
    return created;
  }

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
