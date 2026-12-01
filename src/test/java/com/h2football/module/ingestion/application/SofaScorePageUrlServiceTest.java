package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.provider.sofascore.SofaScoreUrlBuilder;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SofaScorePageUrlServiceTest {
  private final ExternalIdentityService identities = mock(ExternalIdentityService.class);
  private final SofaScorePageUrlService service =
      new SofaScorePageUrlService(identities, new SofaScoreUrlBuilder());

  @Test
  void buildsPageUrlFromCanonicalLeagueAndSeasonMappings() {
    ExternalIdentity league =
        new ExternalIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, "17", 1L);
    league.updateSlugs("premier-league", "england");
    when(identities.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 1L))
        .thenReturn(Optional.of(league));
    when(identities.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 10L))
        .thenReturn(Optional.of("96668"));

    var result = service.buildTournamentSeasonPageUrl(1L, 10L);

    assertThat(result.url())
        .isEqualTo(
            "https://www.sofascore.com/football/tournament/england/premier-league/17#id:96668");
  }

  @Test
  void rejectsMissingLeagueMapping() {
    when(identities.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 1L))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.buildTournamentSeasonPageUrl(1L, 10L))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("league mapping not found");
  }
}
