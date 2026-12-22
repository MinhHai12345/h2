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
public class ModelDegradationMonitoringService {
  private static final int SCALE = 8;
  private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

  private final MatchPredictionSnapshotRepository snapshots;
  private final ModelRegistryEntryRepository registry;

  public ModelDegradationMonitoringService(
      MatchPredictionSnapshotRepository snapshots, ModelRegistryEntryRepository registry) {
    this.snapshots = snapshots;
    this.registry = registry;
  }

  public ModelMonitoringReport monitor(
      Long seasonId, Provider provider, int windowSize, BigDecimal thresholdPercent) {
    validate(seasonId, provider, windowSize, thresholdPercent);

    ModelRegistryEntry champion =
        registry.findFirstByProviderAndStatus(provider, ModelRegistryStatus.CHAMPION).orElse(null);
    if (champion == null) {
      return unavailable(seasonId, provider, "No Champion is registered for this provider");
    }

    List<MatchPredictionSnapshot> latestByMatch =
        latestSnapshots(
            snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
                seasonId, provider),
            champion.getModelVersion());

    List<MatchPredictionSnapshot> evaluated =
        latestByMatch.stream()
            .filter(MatchPredictionSnapshot::isEvaluated)
            .sorted(
                Comparator.comparing(
                        (MatchPredictionSnapshot item) -> item.getMatch().getKickoffAt())
                    .thenComparing(MatchPredictionSnapshot::getComputedAt))
            .toList();

    if (evaluated.size() < windowSize * 2) {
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
          null,
          null,
          null,
          null,
          "At least two complete windows of evaluated matches are required");
    }

    int split = evaluated.size() - windowSize;
    List<MatchPredictionSnapshot> baseline = evaluated.subList(split - windowSize, split);
    List<MatchPredictionSnapshot> recent = evaluated.subList(split, evaluated.size());

    BigDecimal baselineBrier =
        average(baseline.stream().map(MatchPredictionSnapshot::getBrierScore).toList());
    BigDecimal recentBrier =
        average(recent.stream().map(MatchPredictionSnapshot::getBrierScore).toList());
    BigDecimal brierChange = percentageIncrease(baselineBrier, recentBrier);

    List<BigDecimal> baselineGoalErrors = goalErrors(baseline);
    List<BigDecimal> recentGoalErrors = goalErrors(recent);
    BigDecimal baselineGoalMae = average(baselineGoalErrors);
    BigDecimal recentGoalMae = average(recentGoalErrors);
    BigDecimal goalMaeChange =
        baselineGoalMae == null || recentGoalMae == null
            ? null
            : percentageIncrease(baselineGoalMae, recentGoalMae);

    boolean brierDegraded = exceedsThreshold(baselineBrier, recentBrier, thresholdPercent);
    boolean goalDegraded =
        baselineGoalMae != null
            && recentGoalMae != null
            && exceedsThreshold(baselineGoalMae, recentGoalMae, thresholdPercent);
    MonitoringStatus status =
        brierDegraded || goalDegraded
            ? MonitoringStatus.DEGRADATION_DETECTED
            : MonitoringStatus.HEALTHY;

    List<String> signals = new ArrayList<>();
    if (brierDegraded) signals.add("BRIER_SCORE");
    if (goalDegraded) signals.add("EXPECTED_GOALS_MAE");
    String message =
        signals.isEmpty()
            ? "No configured metric exceeded the degradation threshold"
            : "Degradation threshold exceeded for: " + String.join(", ", signals);

    return new ModelMonitoringReport(
        seasonId,
        provider,
        champion.getModelVersion(),
        status,
        windowSize,
        thresholdPercent,
        evaluated.size(),
        baselineBrier,
        recentBrier,
        brierChange,
        baselineGoalMae,
        recentGoalMae,
        goalMaeChange,
        message);
  }

  private List<MatchPredictionSnapshot> latestSnapshots(
      List<MatchPredictionSnapshot> source, String modelVersion) {
    Map<Long, MatchPredictionSnapshot> latest = new HashMap<>();
    for (MatchPredictionSnapshot snapshot : source) {
      if (!modelVersion.equals(snapshot.getModelVersion()) || snapshot.getMatch().getId() == null) {
        continue;
      }
      latest.merge(
          snapshot.getMatch().getId(),
          snapshot,
          (current, candidate) ->
              candidate.getComputedAt().isAfter(current.getComputedAt()) ? candidate : current);
    }
    return latest.values().stream()
        .sorted(Comparator.comparing(item -> item.getMatch().getKickoffAt()))
        .toList();
  }

  private List<BigDecimal> goalErrors(List<MatchPredictionSnapshot> source) {
    List<BigDecimal> values = new ArrayList<>();
    for (MatchPredictionSnapshot item : source) {
      if (item.getHomeGoalAbsoluteError() != null) values.add(item.getHomeGoalAbsoluteError());
      if (item.getAwayGoalAbsoluteError() != null) values.add(item.getAwayGoalAbsoluteError());
    }
    return values;
  }

  private BigDecimal average(List<BigDecimal> values) {
    if (values.isEmpty()) return null;
    return values.stream()
        .reduce(BigDecimal.ZERO, BigDecimal::add)
        .divide(BigDecimal.valueOf(values.size()), SCALE, RoundingMode.HALF_UP);
  }

  private BigDecimal percentageIncrease(BigDecimal baseline, BigDecimal recent) {
    if (baseline == null || recent == null || baseline.signum() == 0) return null;
    return recent
        .subtract(baseline)
        .divide(baseline, SCALE, RoundingMode.HALF_UP)
        .multiply(ONE_HUNDRED)
        .setScale(4, RoundingMode.HALF_UP);
  }

  private boolean exceedsThreshold(BigDecimal baseline, BigDecimal recent, BigDecimal threshold) {
    if (baseline == null || recent == null) return false;
    if (baseline.signum() == 0) return recent.signum() > 0;
    return recent.compareTo(
            baseline.multiply(
                BigDecimal.ONE.add(threshold.divide(ONE_HUNDRED, SCALE, RoundingMode.HALF_UP))))
        > 0;
  }

  private ModelMonitoringReport unavailable(Long seasonId, Provider provider, String message) {
    return new ModelMonitoringReport(
        seasonId,
        provider,
        null,
        MonitoringStatus.NO_CHAMPION,
        0,
        null,
        0,
        null,
        null,
        null,
        null,
        null,
        null,
        message);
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
        || thresholdPercent.compareTo(new BigDecimal("500")) > 0) {
      throw new IllegalArgumentException("thresholdPercent must be between 0 and 500");
    }
  }

  public enum MonitoringStatus {
    NO_CHAMPION,
    INSUFFICIENT_DATA,
    HEALTHY,
    DEGRADATION_DETECTED
  }

  public record ModelMonitoringReport(
      Long seasonId,
      Provider provider,
      String championModelVersion,
      MonitoringStatus status,
      int windowSize,
      BigDecimal thresholdPercent,
      int evaluatedMatchCount,
      BigDecimal baselineBrierScore,
      BigDecimal recentBrierScore,
      BigDecimal brierScoreIncreasePercent,
      BigDecimal baselineExpectedGoalsMae,
      BigDecimal recentExpectedGoalsMae,
      BigDecimal expectedGoalsMaeIncreasePercent,
      String message) {}
}
