package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.match.application.MatchStatisticsApplicationService;
import com.h2football.module.provider.sofascore.SofaScoreMatchProvider;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SofaScoreMatchStatisticsIngestionServiceTest {
  private SofaScoreMatchProvider provider;
  private ExternalIdentityService identities;
  private MatchStatisticsApplicationService statistics;
  private SofaScoreMatchStatisticsIngestionService service;

  @BeforeEach
  void setUp() {
    provider = mock(SofaScoreMatchProvider.class);
    identities = mock(ExternalIdentityService.class);
    statistics = mock(MatchStatisticsApplicationService.class);
    service = new SofaScoreMatchStatisticsIngestionService(provider, identities, statistics);
    when(identities.findCanonicalId(ResourceType.MATCH, Provider.SOFASCORE, "9001"))
        .thenReturn(java.util.Optional.of(101L));
  }

  @Test
  void doesNotDeletePreviouslyStoredStatisticsWhenProviderReturnsAnEmptySnapshot() {
    when(provider.fetchStatistics(9001L)).thenReturn(List.of());

    var result = service.sync(9001L);

    assertThat(result.discoveredStatistics()).isZero();
    assertThat(result.storedStatistics()).isZero();
    verifyNoInteractions(statistics);
  }
}
