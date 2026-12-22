package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.MatchPredictionSnapshot;
import com.h2football.module.analytics.domain.repository.MatchPredictionSnapshotRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ModelCalibrationMonitoringApplicationService {
  private static final int SCALE = 8;
  private final MatchPredictionSnapshotRepository snapshots;

  public ModelCalibrationMonitoringApplicationService(MatchPredictionSnapshotRepository snapshots) {
    this.snapshots = snapshots;
  }

  @Transactional(readOnly = true)
  public List<CalibrationMonitoringReport> monitor(Long seasonId, Provider provider,
      int minimumSampleSize) {
    if (seasonId == null || seasonId < 1 || provider == null
        || minimumSampleSize < 2 || minimumSampleSize > 10000) {
      throw new IllegalArgumentException("Valid season, provider and minimum sample size are required");
    }
    List<MatchPredictionSnapshot> source = snapshots
        .findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(seasonId, provider)
        .stream().filter(MatchPredictionSnapshot::isEvaluated)
        .filter(snapshot -> snapshot.getCalibrationVersion() != null)
        .toList();
    return source.stream().collect(java.util.stream.Collectors.groupingBy(
        MatchPredictionSnapshot::getCalibrationVersion, java.util.TreeMap::new,
        java.util.stream.Collectors.toList())).entrySet().stream().map(entry -> {
          List<MatchPredictionSnapshot> group = entry.getValue();
          boolean sufficient = group.size() >= minimumSampleSize;
          return new CalibrationMonitoringReport(seasonId, provider, entry.getKey(),
              group.size(), minimumSampleSize, sufficient ? "READY" : "INSUFFICIENT_DATA",
              sufficient ? average(group.stream().map(MatchPredictionSnapshot::getBrierScore).toList()) : null,
              sufficient ? average(group.stream().map(MatchPredictionSnapshot::getLogLoss).toList()) : null,
              sufficient ? expectedCalibrationError(group) : null);
        }).toList();
  }

  private BigDecimal average(List<BigDecimal> values) {
    List<BigDecimal> present = values.stream().filter(java.util.Objects::nonNull).toList();
    return present.isEmpty() ? null : present.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
        .divide(BigDecimal.valueOf(present.size()), SCALE, RoundingMode.HALF_UP);
  }

  private BigDecimal expectedCalibrationError(List<MatchPredictionSnapshot> evaluated) {
    BigDecimal total = BigDecimal.ZERO;
    for (int bucketIndex = 0; bucketIndex < 10; bucketIndex++) {
      final int selected = bucketIndex;
      List<MatchPredictionSnapshot> bucket = evaluated.stream()
          .filter(snapshot -> Math.min(9, snapshot.getHomeWinProbability()
              .max(snapshot.getDrawProbability()).max(snapshot.getAwayWinProbability())
              .multiply(BigDecimal.TEN).intValue()) == selected).toList();
      if (bucket.isEmpty()) continue;
      BigDecimal confidence = BigDecimal.ZERO;
      int correct = 0;
      for (MatchPredictionSnapshot snapshot : bucket) {
        BigDecimal home = snapshot.getHomeWinProbability();
        BigDecimal draw = snapshot.getDrawProbability();
        BigDecimal away = snapshot.getAwayWinProbability();
        confidence = confidence.add(home.max(draw).max(away));
        String predicted = home.compareTo(draw) >= 0 && home.compareTo(away) >= 0
            ? "HOME" : draw.compareTo(away) >= 0 ? "DRAW" : "AWAY";
        if (predicted.equals(snapshot.getActualOutcome())) correct++;
      }
      BigDecimal averageConfidence = confidence.divide(BigDecimal.valueOf(bucket.size()), SCALE,
          RoundingMode.HALF_UP);
      BigDecimal accuracy = BigDecimal.valueOf(correct).divide(BigDecimal.valueOf(bucket.size()),
          SCALE, RoundingMode.HALF_UP);
      BigDecimal weight = BigDecimal.valueOf(bucket.size()).divide(
          BigDecimal.valueOf(evaluated.size()), SCALE, RoundingMode.HALF_UP);
      total = total.add(averageConfidence.subtract(accuracy).abs().multiply(weight));
    }
    return total.setScale(SCALE, RoundingMode.HALF_UP);
  }

  public record CalibrationMonitoringReport(Long seasonId, Provider provider,
      String calibrationVersion, int sampleSize, int minimumSampleSize, String status,
      BigDecimal brierScore, BigDecimal logLoss, BigDecimal expectedCalibrationError) {}
}
