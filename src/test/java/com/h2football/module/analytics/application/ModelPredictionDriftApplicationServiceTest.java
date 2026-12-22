package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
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

class ModelPredictionDriftApplicationServiceTest {
  private MatchPredictionSnapshotRepository snapshots;
  private ModelRegistryEntryRepository registry;
  private ModelPredictionDriftApplicationService service;

  @BeforeEach
  void setUp() {
    snapshots = mock(MatchPredictionSnapshotRepository.class);
    registry = mock(ModelRegistryEntryRepository.class);
    service = new ModelPredictionDriftApplicationService(snapshots, registry);
  }

  @Test
  void reportsNoChampionWithoutReadingSnapshots() {
    when(registry.findFirstByProviderAndStatus(Provider.SOFASCORE, ModelRegistryStatus.CHAMPION))
        .thenReturn(Optional.empty());
    assertThat(service.detect(4L, Provider.SOFASCORE, 2, new BigDecimal("0.15")).status())
        .isEqualTo(ModelPredictionDriftApplicationService.DriftStatus.NO_CHAMPION);
  }

  @Test
  void detectsShiftInChampionPredictionDistribution() {
    ModelRegistryEntry champion = new ModelRegistryEntry(Provider.SOFASCORE, "v3", null);
    champion.promote(Instant.parse("2026-01-01T00:00:00Z"));
    when(registry.findFirstByProviderAndStatus(Provider.SOFASCORE, ModelRegistryStatus.CHAMPION))
        .thenReturn(Optional.of(champion));
    doReturn(snapshotsWithProbabilities(List.of("0.60", "0.60"), List.of("0.85", "0.85")))
        .when(snapshots)
        .findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(4L, Provider.SOFASCORE);
    var report = service.detect(4L, Provider.SOFASCORE, 2, new BigDecimal("0.15"));
    assertThat(report.modelVersion()).isEqualTo("v3");
    assertThat(report.status()).isEqualTo(ModelPredictionDriftApplicationService.DriftStatus.DRIFT_DETECTED);
    assertThat(report.outcomeProbabilityShift()).isEqualByComparingTo("0.16666667");
  }

  @Test
  void reportsStableWhenDistributionShiftIsBelowThreshold() {
    ModelRegistryEntry champion = new ModelRegistryEntry(Provider.SOFASCORE, "v3", null);
    champion.promote(Instant.parse("2026-01-01T00:00:00Z"));
    when(registry.findFirstByProviderAndStatus(Provider.SOFASCORE, ModelRegistryStatus.CHAMPION))
        .thenReturn(Optional.of(champion));
    doReturn(snapshotsWithProbabilities(List.of("0.60", "0.60"), List.of("0.62", "0.62")))
        .when(snapshots)
        .findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(4L, Provider.SOFASCORE);
    assertThat(service.detect(4L, Provider.SOFASCORE, 2, new BigDecimal("0.15")).status())
        .isEqualTo(ModelPredictionDriftApplicationService.DriftStatus.STABLE);
  }

  private List<MatchPredictionSnapshot> snapshotsWithProbabilities(List<String> baseline, List<String> recent) {
    List<String> all = new ArrayList<>(baseline);
    all.addAll(recent);
    List<MatchPredictionSnapshot> result = new ArrayList<>();
    for (int i = 0; i < all.size(); i++) {
      Match match = mock(Match.class);
      when(match.getId()).thenReturn((long) i + 1);
      when(match.getKickoffAt()).thenReturn(Instant.parse("2026-01-01T00:00:00Z").plusSeconds(i * 86400L));
      MatchPredictionSnapshot snapshot = mock(MatchPredictionSnapshot.class);
      when(snapshot.getMatch()).thenReturn(match);
      when(snapshot.getModelVersion()).thenReturn("v3");
      when(snapshot.getComputedAt()).thenReturn(Instant.parse("2025-12-31T00:00:00Z").plusSeconds(i));
      when(snapshot.getHomeWinProbability()).thenReturn(new BigDecimal(all.get(i)));
      when(snapshot.getDrawProbability()).thenReturn(new BigDecimal("0.10"));
      when(snapshot.getAwayWinProbability()).thenReturn(BigDecimal.ONE.subtract(new BigDecimal(all.get(i))).subtract(new BigDecimal("0.20")));
      when(snapshot.getPredictedHomeExpectedGoals()).thenReturn(new BigDecimal("1.4"));
      when(snapshot.getPredictedAwayExpectedGoals()).thenReturn(new BigDecimal("1.1"));
      when(snapshot.getBrierScore()).thenReturn(new BigDecimal("0.10"));
      result.add(snapshot);
    }
    return result;
  }
}
