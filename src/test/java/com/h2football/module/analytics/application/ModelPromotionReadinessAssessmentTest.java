package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.h2football.module.analytics.application.ModelEvaluationApplicationService.ModelComparison;
import com.h2football.module.analytics.application.ModelEvaluationApplicationService.ModelComparisonReport;
import com.h2football.module.analytics.domain.model.ModelRegistryEntry;
import com.h2football.module.analytics.domain.model.ModelRegistryStatus;
import com.h2football.module.analytics.domain.repository.ModelActivationHistoryRepository;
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
class ModelPromotionReadinessAssessmentTest {
  @Mock private ModelRegistryEntryRepository registry;
  @Mock private ModelActivationHistoryRepository activationHistory;
  @Mock private ModelEvaluationApplicationService evaluation;
  @Mock private AnalyticsModelStrategyResolver strategyResolver;

  private ModelRegistryApplicationService service;

  @BeforeEach
  void setUp() {
    service =
        new ModelRegistryApplicationService(
            registry,
            activationHistory,
            evaluation,
            strategyResolver,
            Clock.fixed(Instant.parse("2026-12-17T10:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void reportsReadyWhenChallengerLeadsEveryRequiredMetricOnEligibleCommonSample() {
    ModelRegistryEntry champion = champion("model-v3");
    ModelRegistryEntry challenger = challenger("model-v4");
    when(registry.findAllByProviderOrderByStatusAscModelVersionAsc(Provider.SOFASCORE))
        .thenReturn(List.of(champion, challenger));
    when(evaluation.compareSeasonModels(10L, Provider.SOFASCORE, 30))
        .thenReturn(eligibleComparison());

    var result = service.assessPromotionReadiness(Provider.SOFASCORE, "model-v4", 10L, 30);

    assertThat(result.ready()).isTrue();
    assertThat(result.blockers()).isEmpty();
    assertThat(result.currentChampionVersion()).isEqualTo("model-v3");
    assertThat(result.commonMatchSampleSize()).isEqualTo(50);
    assertThat(result.candidateComparison().brierRank()).isEqualTo(1);
    assertThat(challenger.getStatus()).isEqualTo(ModelRegistryStatus.CHALLENGER);
    assertThat(champion.getStatus()).isEqualTo(ModelRegistryStatus.CHAMPION);
    verify(strategyResolver).requireAvailable("model-v4");
    verifyNoInteractions(activationHistory);
  }

  @Test
  void reportsEveryMetricAndSampleBlockerWhenComparisonIsNotEligible() {
    ModelRegistryEntry challenger = challenger("model-v4");
    when(registry.findAllByProviderOrderByStatusAscModelVersionAsc(Provider.SOFASCORE))
        .thenReturn(List.of(challenger));
    ModelComparison candidate =
        new ModelComparison(
            "model-v4", 8, new BigDecimal("0.3"), new BigDecimal("0.7"),
            4, new BigDecimal("1.1"), new BigDecimal("1.2"),
            false, null, null, null, null);
    when(evaluation.compareSeasonModels(10L, Provider.SOFASCORE, 30))
        .thenReturn(
            new ModelComparisonReport(
                10L, Provider.SOFASCORE, 30, 8, false,
                "Common evaluated match sample is below the configured minimum",
                List.of(candidate)));

    var result = service.assessPromotionReadiness(Provider.SOFASCORE, "model-v4", 10L, 30);

    assertThat(result.ready()).isFalse();
    assertThat(result.blockers())
        .anyMatch(reason -> reason.contains("below"))
        .anyMatch(reason -> reason.contains("Brier Score"))
        .anyMatch(reason -> reason.contains("Log Loss"))
        .anyMatch(reason -> reason.contains("Expected Goals MAE"))
        .anyMatch(reason -> reason.contains("Poisson Goal Log Loss"))
        .anyMatch(reason -> reason.contains("minimum sample size"));
  }

  @Test
  void blocksPromotionWhenTheModelImplementationIsNotAvailable() {
    ModelRegistryEntry challenger = challenger("model-v4");
    when(registry.findAllByProviderOrderByStatusAscModelVersionAsc(Provider.SOFASCORE))
        .thenReturn(List.of(challenger));
    doThrow(new ModelStrategyNotFoundException("model-v4"))
        .when(strategyResolver).requireAvailable("model-v4");

    var result = service.assessPromotionReadiness(Provider.SOFASCORE, "model-v4", 10L, 30);

    assertThat(result.ready()).isFalse();
    assertThat(result.blockers()).anyMatch(reason -> reason.contains("No analytics strategy"));
    verifyNoInteractions(evaluation);
  }

  @Test
  void blocksPromotionForAnUnknownVersionWithoutRunningModelEvaluation() {
    when(registry.findAllByProviderOrderByStatusAscModelVersionAsc(Provider.SOFASCORE))
        .thenReturn(List.of());

    var result = service.assessPromotionReadiness(Provider.SOFASCORE, "unknown", 10L, 30);

    assertThat(result.ready()).isFalse();
    assertThat(result.blockers()).containsExactly("Model version is not registered");
    verifyNoInteractions(evaluation, strategyResolver);
  }

  @Test
  void blocksPromotionWhenTheRequestedVersionIsNotAChallenger() {
    ModelRegistryEntry currentChampion = champion("model-v3");
    when(registry.findAllByProviderOrderByStatusAscModelVersionAsc(Provider.SOFASCORE))
        .thenReturn(List.of(currentChampion));

    var result = service.assessPromotionReadiness(Provider.SOFASCORE, "model-v3", 10L, 30);

    assertThat(result.ready()).isFalse();
    assertThat(result.currentChampionVersion()).isEqualTo("model-v3");
    assertThat(result.blockers()).contains("Only a registered Challenger can be promoted");
    verifyNoInteractions(evaluation);
  }

  @Test
  void validatesSeasonAndMinimumSampleSize() {
    assertThatThrownBy(
            () -> service.assessPromotionReadiness(Provider.SOFASCORE, "model-v4", 0L, 30))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> service.assessPromotionReadiness(Provider.SOFASCORE, "model-v4", 10L, 0))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private ModelRegistryEntry champion(String version) {
    ModelRegistryEntry entry = new ModelRegistryEntry(Provider.SOFASCORE, version, null);
    entry.promote(Instant.parse("2026-11-01T00:00:00Z"));
    return entry;
  }

  private ModelRegistryEntry challenger(String version) {
    return new ModelRegistryEntry(Provider.SOFASCORE, version, "Candidate model");
  }

  private ModelComparisonReport eligibleComparison() {
    ModelComparison candidate =
        new ModelComparison(
            "model-v4", 50, new BigDecimal("0.1"), new BigDecimal("0.3"),
            50, new BigDecimal("0.5"), new BigDecimal("0.9"),
            true, 1, 1, 1, 1);
    return new ModelComparisonReport(
        10L, Provider.SOFASCORE, 30, 50, true, null, List.of(candidate));
  }
}
