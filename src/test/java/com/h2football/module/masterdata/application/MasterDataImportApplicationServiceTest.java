package com.h2football.module.masterdata.application;

import static org.mockito.Mockito.*;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.masterdata.domain.repository.LeagueRepository;
import com.h2football.module.masterdata.domain.repository.TeamRepository;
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
}
