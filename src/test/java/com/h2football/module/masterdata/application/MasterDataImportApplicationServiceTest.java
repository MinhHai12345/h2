package com.h2football.module.masterdata.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.repository.LeagueRepository;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.masterdata.domain.repository.TeamRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MasterDataImportApplicationServiceTest {
  private final LeagueRepository leagues = mock(LeagueRepository.class);
  private final TeamRepository teams = mock(TeamRepository.class);
  private final SeasonRepository seasons = mock(SeasonRepository.class);
  private final ExternalIdentityService identities = mock(ExternalIdentityService.class);
  private final MasterDataImportApplicationService service =
      new MasterDataImportApplicationService(leagues, teams, seasons, identities);

  @Test
  void reusesCanonicalTeamWhenProviderIdentityAlreadyExists() {
    Team team = mock(Team.class);
    when(identities.findCanonicalId(any(), eq(Provider.SOFASCORE), eq("42")))
        .thenReturn(Optional.of(9L));
    when(teams.findById(9L)).thenReturn(Optional.of(team));

    service.importTeam(Provider.SOFASCORE, "42", "Arsenal");

    verify(teams, never()).save(any(Team.class));
    verify(identities, never()).register(any(), any(), anyString(), anyLong());
  }

  @Test
  void importsHistoricalSeasonRangeFromCompetitionLabel() {
    League league = mock(League.class);
    when(league.getId()).thenReturn(7L);
    when(identities.findCanonicalId(ResourceType.SEASON, Provider.SOFASCORE, "52186"))
        .thenReturn(Optional.empty());
    when(seasons.findAllByLeagueIdOrderByStartDateDesc(7L)).thenReturn(List.of());
    when(seasons.save(any(Season.class))).thenAnswer(invocation -> invocation.getArgument(0));

    Season imported =
        service.importSeason(
            Provider.SOFASCORE, league, "52186", "1999", "Champions League 99/00");

    assertThat(imported.getSeasonCode()).isEqualTo("1999/2000");
    assertThat(imported.getDisplayName()).isEqualTo("Champions League 99/00");
    assertThat(imported.getStartDate()).isEqualTo(LocalDate.of(1999, 7, 1));
    assertThat(imported.getEndDate()).isEqualTo(LocalDate.of(2000, 6, 30));
  }

  @Test
  void interpretsHistoricalTwoDigitYearsUsingConsistentCenturyPivot() {
    League league = mock(League.class);
    when(league.getId()).thenReturn(7L);
    when(identities.findCanonicalId(ResourceType.SEASON, Provider.SOFASCORE, "season-5051"))
        .thenReturn(Optional.empty());
    when(seasons.findAllByLeagueIdOrderByStartDateDesc(7L)).thenReturn(List.of());
    when(seasons.save(any(Season.class))).thenAnswer(invocation -> invocation.getArgument(0));

    Season imported =
        service.importSeason(
            Provider.SOFASCORE, league, "season-5051", null, "Champions League 50/51");

    assertThat(imported.getSeasonCode()).isEqualTo("1950/1951");
    assertThat(imported.getStartDate()).isEqualTo(LocalDate.of(1950, 7, 1));
    assertThat(imported.getEndDate()).isEqualTo(LocalDate.of(1951, 6, 30));
  }
}
