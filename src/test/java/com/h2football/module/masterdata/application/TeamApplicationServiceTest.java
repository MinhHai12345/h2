package com.h2football.module.masterdata.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.masterdata.domain.repository.TeamRepository;
import org.junit.jupiter.api.Test;

class TeamApplicationServiceTest {
  @Test
  void shouldRejectDuplicateTeamByCanonicalName() {
    TeamRepository teams = mock(TeamRepository.class);
    when(teams.existsByNameIgnoreCase("Arsenal")).thenReturn(true);
    TeamApplicationService service = new TeamApplicationService(teams);

    assertThatThrownBy(() -> service.create("Arsenal"))
        .isInstanceOf(DuplicateMasterDataException.class);
    verify(teams, never()).save(any());
  }
}
