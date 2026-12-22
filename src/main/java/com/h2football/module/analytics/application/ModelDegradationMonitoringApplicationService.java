package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.MatchPredictionSnapshot;
import com.h2football.module.analytics.domain.model.ModelRegistryEntry;
import com.h2football.module.analytics.domain.model.ModelRegistryStatus;
import com.h2football.module.analytics.domain.repository.MatchPredictionSnapshotRepository;
import com.h2football.module.analytics.domain.repository.ModelRegistryEntryRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ModelDegradationMonitoringApplicationService {
  private static final int SCALE = 8;
  private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

  private final ModelRegistryEntryRepository registry;
  private final MatchPredictionSnapshotRepository snapshots;

  public ModelDegradationMonitoringApplicationService(
      ModelRegistryEntryRepository registry, MatchPredictionSnapshotRepository snapshots) {
    this.registry = registry;
    this.snapshots = snapshots;
  }

  public ModelMonitoringReport monitor(
      Long seasonId, Provider provider, int windowSize, BigDecimal thresholdPercent) {
    validate(seasonId, provider, windowSize, thresholdPercent);
    ModelRegistryEntry champion =
        registry.findFirstByProviderAndStatus(provider, ModelRegistryStatus.CHAMPION).orElse(null);
    if (champion == null) {
      return new ModelMonitoringReport(
          seasonId,
          provider,
          null,
          MonitoringStatus.NO_CHAMPION,
          windowSize,
          thresholdPercent,
          0,
          null,
          null,
          false,
          "No Champion is registered for this provider");
    }

    Map<Long, MatchPredictionSnapshot> latestByMatch = new HashMap<>();
    for (MatchPredictionSnapshot snapshot :
        snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
            seasonId, provider)) {
      if (!champion.getModelVersion().equals(snapshot.getModelVersion())
          || snapshot.getMatch() == null
          || snapshot.getMatch().getId() == null) {
        continue;
      }
      latestByMatch.merge(
          snapshot.getMatch().getId(),
          snapshot,
          (current, candidate) -> compareSnapshot(current, candidate) >= 0 ? current : candidate);
    }

    List<MatchPredictionSnapshot> evaluated =
        latestByMatch.values().stream()
            .filter(MatchPredictionSnapshot::isEvaluated)
            .filter(item -> item.getMatch().getKickoffAt() != null)
            .sorted(Comparator.comparing(item -> item.getMatch().getKickoffAt()))
            .toList();
    int required = windowSize * 2;
    if (evaluated.size() < required) {
      return new ModelMonitoringReport(
          seasonId,
          provider,
          champion.getModelVersion(),
          MonitoringStatus.INSUFFICIENT_DATA,
          windowSize,
          thresholdPercent,
          evaluated.size(),
          null,
          null,
          false,
          "Two complete evaluated windows are required");
    }

    int split = evaluated.size() - windowSize;
    List<MatchPredictionSnapshot> baseline = evaluated.subList(split - windowSize, split);
    List<MatchPredictionSnapshot> recent = evaluated.subList(split, evaluated.size());
    MetricComparison brier =
        compare(
            average(baseline.stream().map(MatchPredictionSnapshot::getBrierScore).toList()),
            average(recent.stream().map(MatchPredictionSnapshot::getBrierScore).toList()),
            baseline.size(),
            recent.size(),
            thresholdPercent);

    List<BigDecimal> baselineGoalErrors = goalErrors(baseline);
    List<BigDecimal> recentGoalErrors = goalErrors(recent);
    MetricComparison goalMae =
        baselineGoalErrors.isEmpty() || recentGoalErrors.isEmpty()
            ? null
            : compare(
                average(baselineGoalErrors),
                average(recentGoalErrors),
                baselineGoalErrors.size(),
                recentGoalErrors.size(),
                thresholdPercent);
    boolean degraded = brier.degraded() || (goalMae != null && goalMae.degraded());
    return new ModelMonitoringReport(
        seasonId,
        provider,
        champion.getModelVersion(),
        degraded ? MonitoringStatus.DEGRADATION_DETECTED : MonitoringStatus.HEALTHY,
        windowSize,
        thresholdPercent,
        evaluated.size(),
        brier,
        goalMae,
        degraded,
        degraded
            ? "One or more monitored metrics exceeded the configured degradation threshold"
            : "No monitored metric exceeded the configured degradation threshold");
  }

  private int compareSnapshot(MatchPredictionSnapshot left, MatchPredictionSnapshot right) {
    int computedAt = left.getComputedAt().compareTo(right.getComputedAt());
    if (computedAt != 0) return computedAt;
    Long leftId = left.getId();
    Long rightId = right.getId();
    if (leftId == null || rightId == null) return 0;
    return leftId.compareTo(rightId);
  }

  private List<BigDecimal> goalErrors(List<MatchPredictionSnapshot> source) {
    List<BigDecimal> values = new ArrayList<>();
    for (MatchPredictionSnapshot item : source) {
      if (item.getHomeGoalAbsoluteError() != null && item.getAwayGoalAbsoluteError() != null) {
        values.add(item.getHomeGoalAbsoluteError());
        values.add(item.getAwayGoalAbsoluteError());
      }
    }
    return values;
  }

  private MetricComparison compare(
      BigDecimal baseline,
      BigDecimal recent,
      int baselineSampleSize,
      int recentSampleSize,
      BigDecimal thresholdPercent) {
    boolean degraded;
    BigDecimal increase = null;
    if (baseline.signum() == 0) {
      degraded = recent.compareTo(BigDecimal.ZERO) > 0;
    } else {
      increase =
          recent
              .subtract(baseline)
              .multiply(ONE_HUNDRED)
              .divide(baseline, SCALE, RoundingMode.HALF_UP);
      degraded = increase.compareTo(thresholdPercent) > 0;
    }
    return new MetricComparison(
        baseline, recent, increase, baselineSampleSize, recentSampleSize, degraded);
  }

  private BigDecimal average(List<BigDecimal> values) {
    if (values.isEmpty()) return null;
    return values.stream()
        .reduce(BigDecimal.ZERO, BigDecimal::add)
        .divide(BigDecimal.valueOf(values.size()), SCALE, RoundingMode.HALF_UP);
  }

  private void validate(
      Long seasonId, Provider provider, int windowSize, BigDecimal thresholdPercent) {
    if (seasonId == null || seasonId <= 0 || provider == null) {
      throw new IllegalArgumentException("Positive seasonId and provider are required");
    }
    if (windowSize < 2 || windowSize > 500) {
      throw new IllegalArgumentException("windowSize must be between 2 and 500");
    }
    if (thresholdPercent == null
        || thresholdPercent.signum() < 0
        || thresholdPercent.compareTo(BigDecimal.valueOf(500)) > 0) {
      throw new IllegalArgumentException("thresholdPercent must be between 0 and 500");
    }
  }

  public enum MonitoringStatus {
    NO_CHAMPION,
    INSUFFICIENT_DATA,
    HEALTHY,
    DEGRADATION_DETECTED
  }

  public record MetricComparison(
      BigDecimal baselineAverage,
      BigDecimal recentAverage,
      BigDecimal increasePercent,
      int baselineSampleSize,
      int recentSampleSize,
      boolean degraded) {}

  public record ModelMonitoringReport(
      Long seasonId,
      Provider provider,
      String modelVersion,
      MonitoringStatus status,
      int windowSize,
      BigDecimal thresholdPercent,
      int evaluatedMatchCount,
      MetricComparison brierScore,
      MetricComparison expectedGoalsMae,
      boolean degradationDetected,
      String message) {}
}
