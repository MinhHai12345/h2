package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.h2football.module.analytics.application.ModelEvaluationApplicationService.ModelComparison;
import com.h2football.module.analytics.application.ModelEvaluationApplicationService.ModelComparisonReport;
import com.h2football.module.analytics.domain.model.ModelActivationAction;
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
class ModelRegistryApplicationServiceTest {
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
            Clock.fixed(Instant.parse("2026-12-07T10:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void registersNewVersionAsChallenger() {
    when(registry.findByProviderAndModelVersion(Provider.SOFASCORE, "model-v4"))
        .thenReturn(Optional.empty());
    when(registry.save(any(ModelRegistryEntry.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    ModelRegistryEntry result =
        service.registerChallenger(Provider.SOFASCORE, "model-v4", "candidate");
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
  void promotesChallengerAndWritesImmutableActivationHistory() {
    ModelRegistryEntry challenger = new ModelRegistryEntry(Provider.SOFASCORE, "model-v4", null);
    ModelRegistryEntry champion = new ModelRegistryEntry(Provider.SOFASCORE, "model-v3", null);
    champion.promote(Instant.parse("2026-11-01T00:00:00Z"));
    when(registry.findAllByProviderForUpdate(Provider.SOFASCORE))
        .thenReturn(List.of(champion, challenger));
    when(evaluation.compareSeasonModels(10L, Provider.SOFASCORE, 30))
        .thenReturn(eligibleComparison());
    var result =
        service.promote(
            Provider.SOFASCORE,
            "model-v4",
            10L,
            30,
            "operator",
            "Validated on the latest season sample");

    assertThat(result.status()).isEqualTo(ModelRegistryStatus.CHAMPION);
    assertThat(challenger.getStatus()).isEqualTo(ModelRegistryStatus.CHAMPION);
    assertThat(champion.getStatus()).isEqualTo(ModelRegistryStatus.RETIRED);
    verify(activationHistory)
        .save(
            argThat(
                history ->
                    history.getAction() == ModelActivationAction.PROMOTE
                        && history.getPreviousModelVersion().equals("model-v3")
                        && history.getActiveModelVersion().equals("model-v4")
                        && history.getActor().equals("operator")));
  }

  @Test
  void rollsBackToRetiredVersionAndRecordsHistory() {
    ModelRegistryEntry previous = new ModelRegistryEntry(Provider.SOFASCORE, "model-v3", null);
    previous.promote(Instant.parse("2026-10-01T00:00:00Z"));
    previous.retire(Instant.parse("2026-11-01T00:00:00Z"));
    ModelRegistryEntry current = new ModelRegistryEntry(Provider.SOFASCORE, "model-v4", null);
    current.promote(Instant.parse("2026-11-02T00:00:00Z"));
    when(registry.findAllByProviderForUpdate(Provider.SOFASCORE))
        .thenReturn(List.of(previous, current));

    var result =
        service.rollback(
            Provider.SOFASCORE,
            "model-v3",
            "model-v4",
            "operator",
            "Regression observed in evaluation");

    assertThat(result.activeModelVersion()).isEqualTo("model-v3");
    assertThat(previous.getStatus()).isEqualTo(ModelRegistryStatus.CHAMPION);
    assertThat(current.getStatus()).isEqualTo(ModelRegistryStatus.RETIRED);
    verify(registry).saveAll(List.of(current, previous));
    verify(activationHistory)
        .save(
            argThat(
                history ->
                    history.getAction() == ModelActivationAction.ROLLBACK
                        && history.getPreviousModelVersion().equals("model-v4")
                        && history.getActiveModelVersion().equals("model-v3")));
  }

  @Test
  void rejectsRollbackWhenExpectedChampionIsStale() {
    ModelRegistryEntry current = new ModelRegistryEntry(Provider.SOFASCORE, "model-v4", null);
    current.promote(Instant.parse("2026-11-02T00:00:00Z"));
    when(registry.findAllByProviderForUpdate(Provider.SOFASCORE)).thenReturn(List.of(current));

    assertThatThrownBy(
            () ->
                service.rollback(
                    Provider.SOFASCORE, "model-v3", "model-v2", "operator", "rollback test"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("changed");
    verifyNoInteractions(activationHistory);
  }

  @Test
  void rejectsRollbackToChallenger() {
    ModelRegistryEntry current = new ModelRegistryEntry(Provider.SOFASCORE, "model-v4", null);
    current.promote(Instant.parse("2026-11-02T00:00:00Z"));
    ModelRegistryEntry candidate = new ModelRegistryEntry(Provider.SOFASCORE, "model-v5", null);
    when(registry.findAllByProviderForUpdate(Provider.SOFASCORE))
        .thenReturn(List.of(current, candidate));

    assertThatThrownBy(
            () ->
                service.rollback(
                    Provider.SOFASCORE, "model-v5", "model-v4", "operator", "rollback test"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("retired");
  }

  @Test
  void rejectsRollbackWhenTargetImplementationIsUnavailable() {
    ModelRegistryEntry previous = new ModelRegistryEntry(Provider.SOFASCORE, "model-v3", null);
    previous.promote(Instant.parse("2026-10-01T00:00:00Z"));
    previous.retire(Instant.parse("2026-11-01T00:00:00Z"));
    ModelRegistryEntry current = new ModelRegistryEntry(Provider.SOFASCORE, "model-v4", null);
    current.promote(Instant.parse("2026-11-02T00:00:00Z"));
    when(registry.findAllByProviderForUpdate(Provider.SOFASCORE))
        .thenReturn(List.of(previous, current));
    doThrow(new ModelStrategyNotFoundException("model-v3"))
        .when(strategyResolver)
        .requireAvailable("model-v3");

    assertThatThrownBy(
            () ->
                service.rollback(
                    Provider.SOFASCORE, "model-v3", "model-v4", "operator", "rollback test"))
        .isInstanceOf(ModelStrategyNotFoundException.class);
    verifyNoInteractions(activationHistory);
  }

  private ModelComparisonReport eligibleComparison() {
    ModelComparison candidate =
        new ModelComparison(
            "model-v4",
            50,
            new BigDecimal("0.1"),
            new BigDecimal("0.3"),
            50,
            new BigDecimal("0.5"),
            new BigDecimal("0.9"),
            true,
            1,
            1,
            1,
            1);
    return new ModelComparisonReport(
        10L, Provider.SOFASCORE, 30, 50, true, null, List.of(candidate));
  }
}
