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

class ModelDegradationMonitoringServiceTest {
  private MatchPredictionSnapshotRepository snapshots;
  private ModelRegistryEntryRepository registry;
  private ModelDegradationMonitoringService service;

  @BeforeEach
  void setUp() {
    snapshots = mock(MatchPredictionSnapshotRepository.class);
    registry = mock(ModelRegistryEntryRepository.class);
    service = new ModelDegradationMonitoringService(snapshots, registry);
  }

  @Test
  void detectsBrierAndExpectedGoalsErrorDegradationOnLatestWindow() {
    ModelRegistryEntry champion = new ModelRegistryEntry(Provider.SOFASCORE, "model-v3", null);
    champion.promote(Instant.parse("2026-01-01T00:00:00Z"));
    when(registry.findFirstByProviderAndStatus(Provider.SOFASCORE, ModelRegistryStatus.CHAMPION))
        .thenReturn(Optional.of(champion));
    List<MatchPredictionSnapshot> generatedSnapshots =
        createSnapshots(
            List.of("0.10", "0.12", "0.11", "0.20", "0.25", "0.24"),
            List.of("0.20", "0.22", "0.21", "0.50", "0.60", "0.55"));
    when(snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
            5L, Provider.SOFASCORE))
        .thenReturn(generatedSnapshots);

    var report = service.monitor(5L, Provider.SOFASCORE, 3, new BigDecimal("25"));

    assertThat(report.status())
        .isEqualTo(ModelDegradationMonitoringService.MonitoringStatus.DEGRADATION_DETECTED);
    assertThat(report.baselineBrierScore()).isEqualByComparingTo("0.11");
    assertThat(report.recentBrierScore()).isEqualByComparingTo("0.23");
    assertThat(report.brierScoreIncreasePercent()).isNotNull();
    assertThat(report.expectedGoalsMaeIncreasePercent()).isNotNull();
  }

  @Test
  void reportsHealthyWhenRecentMetricsStayWithinThreshold() {
    ModelRegistryEntry champion = new ModelRegistryEntry(Provider.SOFASCORE, "model-v3", null);
    champion.promote(Instant.parse("2026-01-01T00:00:00Z"));
    when(registry.findFirstByProviderAndStatus(Provider.SOFASCORE, ModelRegistryStatus.CHAMPION))
        .thenReturn(Optional.of(champion));
    List<MatchPredictionSnapshot> generatedSnapshots =
        createSnapshots(
            List.of("0.10", "0.12", "0.11", "0.10", "0.12", "0.11"),
            List.of("0.20", "0.22", "0.21", "0.20", "0.22", "0.21"));
    when(snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
            5L, Provider.SOFASCORE))
        .thenReturn(generatedSnapshots);

    var report = service.monitor(5L, Provider.SOFASCORE, 3, new BigDecimal("25"));

    assertThat(report.status())
        .isEqualTo(ModelDegradationMonitoringService.MonitoringStatus.HEALTHY);
  }

  @Test
  void reportsInsufficientDataWhenTwoFullWindowsAreNotAvailable() {
    ModelRegistryEntry champion = new ModelRegistryEntry(Provider.SOFASCORE, "model-v3", null);
    champion.promote(Instant.parse("2026-01-01T00:00:00Z"));
    when(registry.findFirstByProviderAndStatus(Provider.SOFASCORE, ModelRegistryStatus.CHAMPION))
        .thenReturn(Optional.of(champion));
    List<MatchPredictionSnapshot> generatedSnapshots =
        createSnapshots(List.of("0.10", "0.12", "0.11"), List.of("0.20", "0.22", "0.21"));
    when(snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
            5L, Provider.SOFASCORE))
        .thenReturn(generatedSnapshots);

    var report = service.monitor(5L, Provider.SOFASCORE, 3, new BigDecimal("25"));

    assertThat(report.status())
        .isEqualTo(ModelDegradationMonitoringService.MonitoringStatus.INSUFFICIENT_DATA);
  }

  @Test
  void reportsNoChampionWithoutReadingSnapshots() {
    when(registry.findFirstByProviderAndStatus(Provider.SOFASCORE, ModelRegistryStatus.CHAMPION))
        .thenReturn(Optional.empty());

    var report = service.monitor(5L, Provider.SOFASCORE, 3, new BigDecimal("25"));

    assertThat(report.status())
        .isEqualTo(ModelDegradationMonitoringService.MonitoringStatus.NO_CHAMPION);
  }

  private List<MatchPredictionSnapshot> createSnapshots(
      List<String> brierValues, List<String> goalErrorValues) {
    List<MatchPredictionSnapshot> result = new ArrayList<>();
    for (int index = 0; index < brierValues.size(); index++) {
      Match match = mock(Match.class);
      when(match.getId()).thenReturn((long) index + 1);
      when(match.getKickoffAt())
          .thenReturn(Instant.parse("2026-01-01T00:00:00Z").plusSeconds(index * 86400L));
      MatchPredictionSnapshot snapshot =
          new MatchPredictionSnapshot(
              match,
              Provider.SOFASCORE,
              "model-v3",
              Instant.parse("2026-01-01T00:00:00Z").plusSeconds(index * 86400L - 3600),
              new BigDecimal("0.70"),
              new BigDecimal("0.20"),
              new BigDecimal("0.10"),
              new BigDecimal("1.50"),
              new BigDecimal("0.80"));
      snapshot.evaluate(
          1,
          0,
          new BigDecimal(brierValues.get(index)),
          new BigDecimal("0.30"),
          new BigDecimal(goalErrorValues.get(index)),
          new BigDecimal(goalErrorValues.get(index)),
          new BigDecimal("0.20"),
          new BigDecimal("0.20"),
          Instant.parse("2026-01-02T00:00:00Z").plusSeconds(index * 86400L));
      result.add(snapshot);
    }
    return result;
  }
}
