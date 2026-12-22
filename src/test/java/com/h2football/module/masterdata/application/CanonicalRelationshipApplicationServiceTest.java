package com.h2football.module.masterdata.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.masterdata.domain.repository.*;
import com.h2football.module.player.domain.repository.PlayerRepository;
import com.h2football.module.player.domain.repository.PlayerTeamMembershipRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CanonicalRelationshipApplicationServiceTest {
  private final TeamRepository teams = mock(TeamRepository.class);
  private final SeasonRepository seasons = mock(SeasonRepository.class);
  private final PlayerRepository players = mock(PlayerRepository.class);
  private final CoachRepository coaches = mock(CoachRepository.class);
  private final VenueRepository venues = mock(VenueRepository.class);
  private final TeamSeasonRepository teamSeasons = mock(TeamSeasonRepository.class);
  private final PlayerTeamMembershipRepository playerMemberships =
      mock(PlayerTeamMembershipRepository.class);
  private final CoachTeamMembershipRepository coachMemberships =
      mock(CoachTeamMembershipRepository.class);

  private final CanonicalRelationshipApplicationService service =
      new CanonicalRelationshipApplicationService(
          teams,
          seasons,
          players,
          coaches,
          venues,
          teamSeasons,
          playerMemberships,
          coachMemberships);

  @Test
  void rejectsUnknownTeamBeforeCreatingTeamSeason() {
    when(teams.findById(99L)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.registerTeamSeason(99L, 10L, null))
        .isInstanceOf(MasterDataNotFoundException.class);
    verify(teamSeasons, never()).save(any());
    verifyNoInteractions(seasons);
  }

  @Test
  void rejectsDuplicateTeamSeasonRegistration() {
    when(teams.findById(1L))
        .thenReturn(Optional.of(new com.h2football.module.masterdata.domain.model.Team("Arsenal")));
    when(seasons.findById(2L))
        .thenReturn(
            Optional.of(
                new com.h2football.module.masterdata.domain.model.Season(
                    new com.h2football.module.masterdata.domain.model.League(
                        "EPL", "Premier League"),
                    "2026/2027",
                    "2026/27",
                    java.time.LocalDate.of(2026, 8, 1),
                    java.time.LocalDate.of(2027, 5, 31))));
    when(teamSeasons.findByTeamIdAndSeasonId(1L, 2L))
        .thenReturn(
            Optional.of(mock(com.h2football.module.masterdata.domain.model.TeamSeason.class)));
    assertThatThrownBy(() -> service.registerTeamSeason(1L, 2L, null))
        .isInstanceOf(DuplicateMasterDataException.class);
    verify(teamSeasons, never()).save(any());
  }
}
