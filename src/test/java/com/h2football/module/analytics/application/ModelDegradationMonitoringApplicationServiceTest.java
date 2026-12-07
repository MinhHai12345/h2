package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.analytics.domain.model.MatchPredictionSnapshot;
import com.h2football.module.analytics.domain.model.ModelRegistryEntry;
import com.h2football.module.analytics.domain.model.ModelRegistryStatus;
import com.h2football.module.analytics.domain.repository.MatchPredictionSnapshotRepository;
import com.h2football.module.analytics.domain.repository.ModelRegistryEntryRepository;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.match.domain.model.Match;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ModelDegradationMonitoringApplicationServiceTest {
  private ModelRegistryEntryRepository registry;
  private MatchPredictionSnapshotRepository snapshots;
  private ModelDegradationMonitoringApplicationService service;

  @BeforeEach
  void setUp() {
    registry = mock(ModelRegistryEntryRepository.class);
    snapshots = mock(MatchPredictionSnapshotRepository.class);
    service = new ModelDegradationMonitoringApplicationService(registry, snapshots);
  }

  @Test
  void returnsNoChampionWithoutReadingSnapshots() {
    when(registry.findFirstByProviderAndStatus(Provider.SOFASCORE, ModelRegistryStatus.CHAMPION))
        .thenReturn(Optional.empty());

    var report = service.monitor(5L, Provider.SOFASCORE, 2, new BigDecimal("25"));

    assertThat(report.status()).isEqualTo(
        ModelDegradationMonitoringApplicationService.MonitoringStatus.NO_CHAMPION);
    assertThat(report.modelVersion()).isNull();
  }

  @Test
  void detectsDegradationWhenRecentBrierExceedsThreshold() {
    registerChampion();
    List<MatchPredictionSnapshot> generatedSnapshots = snapshotsWithBrier(
            List.of("0.10", "0.10", "0.10", "0.10"),
            List.of("0.20", "0.20", "0.20", "0.20"));
    when(snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
        5L, Provider.SOFASCORE)).thenReturn(generatedSnapshots);

    var report = service.monitor(5L, Provider.SOFASCORE, 2, new BigDecimal("25"));

    assertThat(report.brierScore().baselineAverage()).isEqualByComparingTo("0.10000000");
    assertThat(report.brierScore().recentAverage()).isEqualByComparingTo("0.20000000");
    assertThat(report.brierScore().degraded()).isTrue();
    assertThat(report.status()).isEqualTo(
        ModelDegradationMonitoringApplicationService.MonitoringStatus.DEGRADATION_DETECTED);
    assertThat(report.brierScore().increasePercent()).isEqualByComparingTo("100.00000000");
  }

  @Test
  void reportsInsufficientDataUntilTwoFullWindowsAreAvailable() {
    registerChampion();
    List<MatchPredictionSnapshot> generatedSnapshots = snapshotsWithBrier(
            List.of("0.10", "0.10", "0.10"), List.of());
    when(snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
        5L, Provider.SOFASCORE)).thenReturn(generatedSnapshots);

    var report = service.monitor(5L, Provider.SOFASCORE, 2, new BigDecimal("25"));

    assertThat(report.status()).isEqualTo(
        ModelDegradationMonitoringApplicationService.MonitoringStatus.INSUFFICIENT_DATA);
    assertThat(report.evaluatedMatchCount()).isEqualTo(3);
  }

  @Test
  void reportsHealthyWhenMetricIncreaseDoesNotExceedThreshold() {
    registerChampion();
    List<MatchPredictionSnapshot> generatedSnapshots = snapshotsWithBrier(
            List.of("0.10", "0.10"), List.of("0.12", "0.12"));
    when(snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
        5L, Provider.SOFASCORE)).thenReturn(generatedSnapshots);

    var report = service.monitor(5L, Provider.SOFASCORE, 2, new BigDecimal("25"));

    assertThat(report.status()).isEqualTo(
        ModelDegradationMonitoringApplicationService.MonitoringStatus.HEALTHY);
  }

  private void registerChampion() {
    ModelRegistryEntry champion = new ModelRegistryEntry(Provider.SOFASCORE, "model-v3", null);
    champion.promote(Instant.parse("2026-01-01T00:00:00Z"));
    when(registry.findFirstByProviderAndStatus(Provider.SOFASCORE, ModelRegistryStatus.CHAMPION))
        .thenReturn(Optional.of(champion));
  }

  private List<MatchPredictionSnapshot> snapshotsWithBrier(
      List<String> baseline, List<String> recent) {
    List<MatchPredictionSnapshot> result = new ArrayList<>();
    List<String> all = new ArrayList<>(baseline);
    all.addAll(recent);
    for (int index = 0; index < all.size(); index++) {
      Match match = mock(Match.class);
      when(match.getId()).thenReturn((long) index + 1);
      when(match.getKickoffAt()).thenReturn(
          Instant.parse("2026-01-01T00:00:00Z").plusSeconds(index * 86400L));
      MatchPredictionSnapshot snapshot = mock(MatchPredictionSnapshot.class);
      when(snapshot.getMatch()).thenReturn(match);
      when(snapshot.getModelVersion()).thenReturn("model-v3");
      when(snapshot.getComputedAt()).thenReturn(
          Instant.parse("2025-12-31T12:00:00Z").plusSeconds(index));
      when(snapshot.isEvaluated()).thenReturn(true);
      when(snapshot.getBrierScore()).thenReturn(new BigDecimal(all.get(index)));
      result.add(snapshot);
    }
    return result;
  }
}
