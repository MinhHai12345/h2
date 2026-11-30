package com.h2football.module.masterdata.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.masterdata.domain.repository.LeagueRepository;
import org.junit.jupiter.api.Test;

class LeagueApplicationServiceTest {
  @Test
  void shouldRejectDuplicateLeagueCode() {
    LeagueRepository leagues = mock(LeagueRepository.class);
    when(leagues.existsByCode("EPL")).thenReturn(true);
    LeagueApplicationService service = new LeagueApplicationService(leagues);

    assertThatThrownBy(() -> service.create("epl", "Premier League"))
        .isInstanceOf(DuplicateMasterDataException.class);
    verify(leagues, never()).save(any());
  }
}
