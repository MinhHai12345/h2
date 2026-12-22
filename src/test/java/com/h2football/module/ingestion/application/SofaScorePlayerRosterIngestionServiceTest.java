package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.model.TeamSeason;
import com.h2football.module.player.application.PlayerApplicationService;
import com.h2football.module.player.application.PlayerTeamMembershipApplicationService;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScorePlayerSnapshot;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SofaScorePlayerRosterIngestionServiceTest {
  private final SofaScoreMasterDataProvider provider = mock(SofaScoreMasterDataProvider.class);
  private final ExternalIdentityService identities = mock(ExternalIdentityService.class);
  private final PlayerApplicationService players = mock(PlayerApplicationService.class);
  private final PlayerTeamMembershipApplicationService memberships =
      mock(PlayerTeamMembershipApplicationService.class);
  private final SofaScorePlayerRosterIngestionService service =
      new SofaScorePlayerRosterIngestionService(provider, identities, players, memberships);

  @Test
  void importsRosterPlayersUsingProviderIdentity() {
    when(identities.findCanonicalId(ResourceType.TEAM, Provider.SOFASCORE, "17"))
        .thenReturn(Optional.of(4L));
    when(provider.fetchTeamPlayers(17))
        .thenReturn(
            List.of(
                new SofaScorePlayerSnapshot("101", "Player One", "P. One", "player-one", "F"),
                new SofaScorePlayerSnapshot("102", "Player Two", "P. Two", "player-two", "M")));

    var result = service.sync(17);

    assertThat(result.discoveredPlayers()).isEqualTo(2);
    assertThat(result.importedPlayers()).isEqualTo(2);
    assertThat(result.upsertedMemberships()).isZero();
    verify(players)
        .upsertFromProvider(
            eq(Provider.SOFASCORE), eq("101"), any(PlayerApplicationService.PlayerInput.class));
    verify(players)
        .upsertFromProvider(
            eq(Provider.SOFASCORE), eq("102"), any(PlayerApplicationService.PlayerInput.class));
    verifyNoInteractions(memberships);
  }

  @Test
  void recordsPlayerMembershipForTheCorrectTeamAndSeason() {
    Team team = mock(Team.class);
    Season season = mock(Season.class);
    TeamSeason teamSeason = mock(TeamSeason.class);
    when(team.getId()).thenReturn(4L);
    when(season.getId()).thenReturn(90L);
    when(teamSeason.getTeam()).thenReturn(team);
    when(teamSeason.getSeason()).thenReturn(season);
    when(identities.findCanonicalId(ResourceType.TEAM, Provider.SOFASCORE, "17"))
        .thenReturn(Optional.of(4L));
    when(provider.fetchTeamPlayers(17))
        .thenReturn(
            List.of(
                new SofaScorePlayerSnapshot(
                    "101",
                    "Player One",
                    "P. One",
                    "player-one",
                    "F",
                    9,
                    "https://img.sofascore.com/api/v1/player/101/image")));
    when(players.upsertFromProvider(
            eq(Provider.SOFASCORE), eq("101"), any(PlayerApplicationService.PlayerInput.class)))
        .thenReturn(101L);

    var result = service.sync(17, teamSeason);

    assertThat(result.importedPlayers()).isEqualTo(1);
    assertThat(result.upsertedMemberships()).isEqualTo(1);
    verify(memberships).upsertRosterMembership(101L, 4L, 90L, 9, "F");
    verify(memberships).reconcileRoster(eq(4L), eq(90L), anySet(), any(java.time.LocalDate.class));
  }

  @Test
  void rejectsTeamSeasonWhenItDoesNotMatchProviderTeamIdentity() {
    Team team = mock(Team.class);
    TeamSeason teamSeason = mock(TeamSeason.class);
    when(team.getId()).thenReturn(99L);
    when(teamSeason.getTeam()).thenReturn(team);
    when(identities.findCanonicalId(ResourceType.TEAM, Provider.SOFASCORE, "17"))
        .thenReturn(Optional.of(4L));

    assertThatThrownBy(() -> service.sync(17, teamSeason))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("does not match");
    verifyNoInteractions(provider, players, memberships);
  }

  @Test
  void requiresTeamToBeSynchronizedFirst() {
    when(identities.findCanonicalId(ResourceType.TEAM, Provider.SOFASCORE, "17"))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.sync(17))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("synchronize teams");
    verifyNoInteractions(provider, players, memberships);
  }
}
