package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.analytics.domain.model.ModelRegistryEntry;
import com.h2football.module.analytics.domain.model.ModelRegistryStatus;
import com.h2football.module.analytics.domain.repository.ModelRegistryEntryRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AnalyticsModelStrategyResolverTest {
  private final ModelRegistryEntryRepository registry = mock(ModelRegistryEntryRepository.class);
  private final AnalyticsModelStrategy defaultStrategy =
      mock(AnalyticsModelStrategy.class);
  private final AnalyticsModelStrategy candidateStrategy =
      mock(AnalyticsModelStrategy.class);

  @Test
  void usesDefaultImplementationWhenProviderHasNoChampion() {
    when(defaultStrategy.modelVersion())
        .thenReturn(PoissonEmaPlayerImpactModelStrategy.MODEL_VERSION);
    AnalyticsModelStrategyResolver resolver =
        new AnalyticsModelStrategyResolver(registry, List.of(defaultStrategy));
    when(registry.findFirstByProviderAndStatus(Provider.SOFASCORE, ModelRegistryStatus.CHAMPION))
        .thenReturn(Optional.empty());

    assertThat(resolver.resolve(Provider.SOFASCORE)).isSameAs(defaultStrategy);
  }

  @Test
  void selectsRegisteredChampionImplementation() {
    when(defaultStrategy.modelVersion())
        .thenReturn(PoissonEmaPlayerImpactModelStrategy.MODEL_VERSION);
    when(candidateStrategy.modelVersion()).thenReturn("poisson-candidate-v4");
    ModelRegistryEntry champion =
        new ModelRegistryEntry(Provider.SOFASCORE, "poisson-candidate-v4", "candidate");
    champion.promote(Instant.parse("2026-12-07T10:00:00Z"));
    when(registry.findFirstByProviderAndStatus(Provider.SOFASCORE, ModelRegistryStatus.CHAMPION))
        .thenReturn(Optional.of(champion));
    AnalyticsModelStrategyResolver resolver =
        new AnalyticsModelStrategyResolver(registry, List.of(defaultStrategy, candidateStrategy));

    assertThat(resolver.resolve(Provider.SOFASCORE)).isSameAs(candidateStrategy);
  }

  @Test
  void failsClosedWhenChampionImplementationIsMissing() {
    when(defaultStrategy.modelVersion())
        .thenReturn(PoissonEmaPlayerImpactModelStrategy.MODEL_VERSION);
    ModelRegistryEntry champion =
        new ModelRegistryEntry(Provider.SOFASCORE, "missing-v9", "not deployed");
    champion.promote(Instant.parse("2026-12-07T10:00:00Z"));
    when(registry.findFirstByProviderAndStatus(Provider.SOFASCORE, ModelRegistryStatus.CHAMPION))
        .thenReturn(Optional.of(champion));
    AnalyticsModelStrategyResolver resolver =
        new AnalyticsModelStrategyResolver(registry, List.of(defaultStrategy));

    assertThatThrownBy(() -> resolver.resolve(Provider.SOFASCORE))
        .isInstanceOf(ModelStrategyNotFoundException.class)
        .hasMessageContaining("missing-v9");
  }
}
