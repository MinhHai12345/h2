package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.h2football.module.analytics.application.ModelEvaluationApplicationService.ModelComparison;
import com.h2football.module.analytics.application.ModelEvaluationApplicationService.ModelComparisonReport;
import com.h2football.module.analytics.domain.model.ModelRegistryEntry;
import com.h2football.module.analytics.domain.model.ModelRegistryStatus;
import com.h2football.module.analytics.domain.repository.ModelRegistryEntryRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ModelRegistryApplicationServiceTest {
  @Mock private ModelRegistryEntryRepository registry;
  @Mock private ModelEvaluationApplicationService evaluation;
  @Mock private AnalyticsModelStrategyResolver strategyResolver;
  private ModelRegistryApplicationService service;

  @BeforeEach
  void setUp() {
    service = new ModelRegistryApplicationService(
        registry, evaluation, strategyResolver, Clock.fixed(Instant.parse("2026-12-07T10:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void registersNewVersionAsChallenger() {
    when(registry.findByProviderAndModelVersion(Provider.SOFASCORE, "model-v4"))
        .thenReturn(Optional.empty());
    when(registry.save(any(ModelRegistryEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));

    ModelRegistryEntry result = service.registerChallenger(Provider.SOFASCORE, "model-v4", "candidate");

    assertThat(result.getStatus()).isEqualTo(ModelRegistryStatus.CHALLENGER);
    verify(registry).save(any(ModelRegistryEntry.class));
  }

  @Test
  void rejectsDuplicateVersion() {
    when(registry.findByProviderAndModelVersion(Provider.SOFASCORE, "model-v4"))
        .thenReturn(Optional.of(new ModelRegistryEntry(Provider.SOFASCORE, "model-v4", null)));

    assertThatThrownBy(() -> service.registerChallenger(Provider.SOFASCORE, "model-v4", null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void promotesChallengerOnlyWhenItRanksFirstAcrossAllMetricsAndRetiresCurrentChampion() {
    ModelRegistryEntry challenger = new ModelRegistryEntry(Provider.SOFASCORE, "model-v4", null);
    ModelRegistryEntry champion = new ModelRegistryEntry(Provider.SOFASCORE, "model-v3", null);
    champion.promote(Instant.parse("2026-11-01T00:00:00Z"));
    when(registry.findAllByProviderForUpdate(Provider.SOFASCORE))
        .thenReturn(List.of(champion, challenger));
    when(evaluation.compareSeasonModels(10L, Provider.SOFASCORE, 30))
        .thenReturn(eligibleComparison());

    var result = service.promote(Provider.SOFASCORE, "model-v4", 10L, 30);

    assertThat(result.status()).isEqualTo(ModelRegistryStatus.CHAMPION);
    assertThat(challenger.getStatus()).isEqualTo(ModelRegistryStatus.CHAMPION);
    assertThat(champion.getStatus()).isEqualTo(ModelRegistryStatus.RETIRED);
    verify(registry).save(challenger);
  }

  @Test
  void blocksPromotionWhenCommonSampleIsInsufficient() {
    ModelRegistryEntry challenger = new ModelRegistryEntry(Provider.SOFASCORE, "model-v4", null);
    when(registry.findAllByProviderForUpdate(Provider.SOFASCORE)).thenReturn(List.of(challenger));
    when(evaluation.compareSeasonModels(10L, Provider.SOFASCORE, 30))
        .thenReturn(new ModelComparisonReport(10L, Provider.SOFASCORE, 30, 12, false,
            "Common evaluated match sample is below the configured minimum", List.of()));

    assertThatThrownBy(() -> service.promote(Provider.SOFASCORE, "model-v4", 10L, 30))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("below");
    assertThat(challenger.getStatus()).isEqualTo(ModelRegistryStatus.CHALLENGER);
  }

  @Test
  void blocksPromotionWhenCandidateDoesNotLeadEveryMetric() {
    ModelRegistryEntry challenger = new ModelRegistryEntry(Provider.SOFASCORE, "model-v4", null);
    when(registry.findAllByProviderForUpdate(Provider.SOFASCORE)).thenReturn(List.of(challenger));
    ModelComparison candidate = new ModelComparison("model-v4", 50,
        new BigDecimal("0.2"), new BigDecimal("0.5"), 50,
        new BigDecimal("0.8"), new BigDecimal("1.1"), true, 1, 2, 1, 1);
    when(evaluation.compareSeasonModels(10L, Provider.SOFASCORE, 30))
        .thenReturn(new ModelComparisonReport(10L, Provider.SOFASCORE, 30, 50, true, null, List.of(candidate)));

    assertThatThrownBy(() -> service.promote(Provider.SOFASCORE, "model-v4", 10L, 30))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("rank 1");
  }

  private ModelComparisonReport eligibleComparison() {
    ModelComparison candidate = new ModelComparison("model-v4", 50,
        new BigDecimal("0.1"), new BigDecimal("0.3"), 50,
        new BigDecimal("0.5"), new BigDecimal("0.9"), true, 1, 1, 1, 1);
    return new ModelComparisonReport(10L, Provider.SOFASCORE, 30, 50, true, null, List.of(candidate));
  }
}
