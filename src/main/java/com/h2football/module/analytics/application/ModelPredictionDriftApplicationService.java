package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.MatchPredictionSnapshot;
import com.h2football.module.analytics.domain.repository.MatchPredictionSnapshotRepository;
import com.h2football.module.analytics.domain.model.ModelRegistryStatus;
import com.h2football.module.analytics.domain.repository.ModelRegistryEntryRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ModelPredictionDriftApplicationService {
  private static final int SCALE = 8;
  private final MatchPredictionSnapshotRepository snapshots;
  private final ModelRegistryEntryRepository registry;

  public ModelPredictionDriftApplicationService(MatchPredictionSnapshotRepository snapshots,
      ModelRegistryEntryRepository registry) {
    this.snapshots = snapshots;
    this.registry = registry;
  }

  public PredictionDriftReport detect(Long seasonId, Provider provider, int windowSize,
      BigDecimal threshold) {
    if (seasonId == null || seasonId <= 0 || provider == null)
      throw new IllegalArgumentException("Positive seasonId and provider are required");
    if (windowSize < 2 || windowSize > 500)
      throw new IllegalArgumentException("windowSize must be between 2 and 500");
    if (threshold == null || threshold.signum() <= 0 || threshold.compareTo(BigDecimal.ONE) > 0)
      throw new IllegalArgumentException("threshold must be greater than 0 and at most 1");

    String championVersion = registry.findFirstByProviderAndStatus(provider, ModelRegistryStatus.CHAMPION)
        .map(entry -> entry.getModelVersion()).orElse(null);
    if (championVersion == null) return new PredictionDriftReport(seasonId, provider, null,
        DriftStatus.NO_CHAMPION, windowSize, threshold, 0, null, null, null,
        "No Champion is registered for this provider");
    Map<Long, MatchPredictionSnapshot> latest = new HashMap<>();
    for (MatchPredictionSnapshot snapshot : snapshots
        .findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(seasonId, provider)) {
      if (snapshot.getMatch() == null || snapshot.getMatch().getId() == null
          || snapshot.getMatch().getKickoffAt() == null) continue;
      if (!championVersion.equals(snapshot.getModelVersion())) continue;
      latest.merge(snapshot.getMatch().getId(), snapshot,
          (left, right) -> left.getComputedAt().compareTo(right.getComputedAt()) >= 0 ? left : right);
    }

    return evaluate(seasonId, provider, championVersion,
        latest.values().stream()
            .sorted(Comparator.comparing(item -> item.getMatch().getKickoffAt())).toList(),
        windowSize, threshold);
  }

  private PredictionDriftReport evaluate(Long seasonId, Provider provider, String version,
      List<MatchPredictionSnapshot> items, int windowSize, BigDecimal threshold) {
    if (items.size() < windowSize * 2)
      return new PredictionDriftReport(seasonId, provider, version, DriftStatus.INSUFFICIENT_DATA,
          windowSize, threshold, items.size(), null, null, null, "Insufficient prediction snapshots");
    int split = items.size() - windowSize;
    List<MatchPredictionSnapshot> baseline = items.subList(split - windowSize, split);
    List<MatchPredictionSnapshot> recent = items.subList(split, items.size());
    BigDecimal outcomeShift = meanAbsoluteShift(
        mean(baseline.stream().map(item -> item.getHomeWinProbability()).toList()),
        mean(recent.stream().map(item -> item.getHomeWinProbability()).toList()),
        mean(baseline.stream().map(item -> item.getDrawProbability()).toList()),
        mean(recent.stream().map(item -> item.getDrawProbability()).toList()),
        mean(baseline.stream().map(item -> item.getAwayWinProbability()).toList()),
        mean(recent.stream().map(item -> item.getAwayWinProbability()).toList()));
    List<BigDecimal> baselineXg = expectedGoals(baseline);
    List<BigDecimal> recentXg = expectedGoals(recent);
    BigDecimal xgShift = baselineXg.isEmpty() || recentXg.isEmpty() ? null
        : relativeShift(mean(baselineXg), mean(recentXg));
    boolean drift = outcomeShift.compareTo(threshold) > 0
        || xgShift != null && xgShift.compareTo(threshold) > 0;
    return new PredictionDriftReport(seasonId, provider, version,
        drift ? DriftStatus.DRIFT_DETECTED : DriftStatus.STABLE, windowSize, threshold,
        items.size(), outcomeShift, xgShift,
        mean(recent.stream().map(MatchPredictionSnapshot::getBrierScore).filter(v -> v != null).toList()),
        drift ? "Prediction distribution shifted beyond the configured threshold"
            : "No material prediction distribution shift detected");
  }

  private List<BigDecimal> expectedGoals(List<MatchPredictionSnapshot> source) {
    return source.stream().flatMap(item -> java.util.stream.Stream.of(
        item.getPredictedHomeExpectedGoals(), item.getPredictedAwayExpectedGoals()))
        .filter(value -> value != null).toList();
  }

  private BigDecimal meanAbsoluteShift(BigDecimal bHome, BigDecimal rHome,
      BigDecimal bDraw, BigDecimal rDraw, BigDecimal bAway, BigDecimal rAway) {
    return bHome.subtract(rHome).abs().add(bDraw.subtract(rDraw).abs())
        .add(bAway.subtract(rAway).abs()).divide(BigDecimal.valueOf(3), SCALE, RoundingMode.HALF_UP);
  }

  private BigDecimal relativeShift(BigDecimal baseline, BigDecimal recent) {
    if (baseline.signum() == 0) return recent.signum() == 0 ? BigDecimal.ZERO : BigDecimal.ONE;
    return recent.subtract(baseline).abs().divide(baseline.abs(), SCALE, RoundingMode.HALF_UP);
  }

  private BigDecimal mean(List<BigDecimal> values) {
    if (values.isEmpty()) return BigDecimal.ZERO;
    return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
        .divide(BigDecimal.valueOf(values.size()), SCALE, RoundingMode.HALF_UP);
  }

  public enum DriftStatus { NO_CHAMPION, INSUFFICIENT_DATA, STABLE, DRIFT_DETECTED }
  public record PredictionDriftReport(Long seasonId, Provider provider, String modelVersion,
      DriftStatus status, int windowSize, BigDecimal threshold, int predictionCount,
      BigDecimal outcomeProbabilityShift, BigDecimal expectedGoalsShift,
      BigDecimal recentAverageBrierScore, String message) {}
}
