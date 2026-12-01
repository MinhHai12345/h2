package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.player.application.PlayerApplicationService;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScorePlayerSnapshot;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SofaScorePlayerRosterIngestionServiceTest {
  private final SofaScoreMasterDataProvider provider = mock(SofaScoreMasterDataProvider.class);
  private final ExternalIdentityService identities = mock(ExternalIdentityService.class);
  private final PlayerApplicationService players = mock(PlayerApplicationService.class);
  private final SofaScorePlayerRosterIngestionService service =
      new SofaScorePlayerRosterIngestionService(provider, identities, players);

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
    verify(players)
        .upsertFromProvider(
            eq(Provider.SOFASCORE), eq("101"), any(PlayerApplicationService.PlayerInput.class));
    verify(players)
        .upsertFromProvider(
            eq(Provider.SOFASCORE), eq("102"), any(PlayerApplicationService.PlayerInput.class));
  }

  @Test
  void requiresTeamToBeSynchronizedFirst() {
    when(identities.findCanonicalId(ResourceType.TEAM, Provider.SOFASCORE, "17"))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.sync(17))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("synchronize teams");
    verifyNoInteractions(provider, players);
  }
}
