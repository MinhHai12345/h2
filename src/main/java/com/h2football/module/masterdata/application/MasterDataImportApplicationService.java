package com.h2football.module.masterdata.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.repository.LeagueRepository;
import com.h2football.module.masterdata.domain.repository.TeamRepository;
import com.h2football.module.provider.standardization.ProviderDataStandardizer;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class MasterDataImportApplicationService {
  private final LeagueRepository leagues;
  private final TeamRepository teams;
  private final ExternalIdentityService identities;

  public MasterDataImportApplicationService(
      LeagueRepository leagues, TeamRepository teams, ExternalIdentityService identities) {
    this.leagues = leagues;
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
