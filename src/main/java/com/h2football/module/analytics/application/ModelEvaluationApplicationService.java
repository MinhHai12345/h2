package com.h2football.module.analytics.application;

import com.h2football.module.analytics.application.ModelEvaluationCalculator.EvaluationMetrics;
import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.analytics.domain.model.MatchPredictionSnapshot;
import com.h2football.module.analytics.domain.repository.MatchPredictionSnapshotRepository;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.match.domain.model.Match;
import com.h2football.module.match.domain.model.MatchStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ModelEvaluationApplicationService {
  private static final int CALIBRATION_BUCKET_COUNT = 10;
  private static final int SCALE = 8;

  private final MatchPredictionSnapshotRepository snapshots;
  private final ModelEvaluationCalculator calculator;
  private final Clock clock;

  public ModelEvaluationApplicationService(
      MatchPredictionSnapshotRepository snapshots,
      ModelEvaluationCalculator calculator,
      Clock clock) {
    this.snapshots = snapshots;
    this.calculator = calculator;
    this.clock = clock;
  }

  public void recordPreMatchSnapshot(MatchAnalytics analytics) {
    if (analytics == null || analytics.getStatus() != MatchAnalyticsStatus.READY) {
      return;
    }
    Match match = analytics.getMatch();
    if (match.getKickoffAt() == null || !analytics.getComputedAt().isBefore(match.getKickoffAt())) {
      return;
    }
    if (snapshots.existsByMatchIdAndProviderAndModelVersionAndComputedAt(
        match.getId(),
        analytics.getProvider(),
        analytics.getModelVersion(),
        analytics.getComputedAt())) {
      return;
    }
    snapshots.save(
        new MatchPredictionSnapshot(
            match,
            analytics.getProvider(),
            analytics.getModelVersion(),
            analytics.getComputedAt(),
            analytics.getHomeWinProbability(),
            analytics.getDrawProbability(),
            analytics.getAwayWinProbability(),
        analytics.getHomeExpectedGoals(),
        analytics.getAwayExpectedGoals(),
        analytics.getCalibrationVersion()));
  }

  public List<ModelEvaluationReport> evaluateSeason(Long seasonId, Provider provider) {
    validate(seasonId, provider);
    List<MatchPredictionSnapshot> source = loadSnapshots(seasonId, provider);
    Instant evaluatedAt = Instant.now(clock);
    Map<String, Integer> newlyEvaluatedByVersion = new HashMap<>();

    for (MatchPredictionSnapshot snapshot : source) {
      Match match = snapshot.getMatch();
      if (match.getStatus() != MatchStatus.FINISHED
          || match.getHomeScore() == null
          || match.getAwayScore() == null
          || snapshot.hasResult(match.getHomeScore(), match.getAwayScore())) {
        continue;
      }
      EvaluationMetrics metrics =
          calculator.calculate(snapshot.getHomeWinProbability(), snapshot.getDrawProbability(),
              snapshot.getAwayWinProbability(), match.getHomeScore(), match.getAwayScore());
      ModelEvaluationCalculator.GoalMetrics homeGoalMetrics = null;
      ModelEvaluationCalculator.GoalMetrics awayGoalMetrics = null;
      if (snapshot.getPredictedHomeExpectedGoals() != null
          && snapshot.getPredictedAwayExpectedGoals() != null) {
        homeGoalMetrics = calculator.calculateGoalMetrics(snapshot.getPredictedHomeExpectedGoals(), match.getHomeScore());
        awayGoalMetrics = calculator.calculateGoalMetrics(snapshot.getPredictedAwayExpectedGoals(), match.getAwayScore());
      }
      snapshot.evaluate(match.getHomeScore(), match.getAwayScore(), metrics.brierScore(), metrics.logLoss(),
          homeGoalMetrics == null ? null : homeGoalMetrics.absoluteError(),
          awayGoalMetrics == null ? null : awayGoalMetrics.absoluteError(),
          homeGoalMetrics == null ? null : homeGoalMetrics.poissonLogLoss(),
          awayGoalMetrics == null ? null : awayGoalMetrics.poissonLogLoss(), evaluatedAt);
      newlyEvaluatedByVersion.merge(snapshot.getModelVersion(), 1, Integer::sum);
    }
    return summarize(seasonId, provider, source, newlyEvaluatedByVersion);
  }

  @Transactional(readOnly = true)
  public List<ModelEvaluationReport> findSeasonEvaluation(Long seasonId, Provider provider) {
    validate(seasonId, provider);
    return summarize(seasonId, provider, loadSnapshots(seasonId, provider), Map.of());
  }

  private List<MatchPredictionSnapshot> loadSnapshots(Long seasonId, Provider provider) {
    return snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
        seasonId, provider);
  }

  private List<ModelEvaluationReport> summarize(
      Long seasonId,
      Provider provider,
      List<MatchPredictionSnapshot> source,
      Map<String, Integer> newlyEvaluatedByVersion) {
    Map<String, List<MatchPredictionSnapshot>> byVersion =
        source.stream()
            .collect(
                Collectors.groupingBy(
                    MatchPredictionSnapshot::getModelVersion,
                    java.util.TreeMap::new,
                    Collectors.toList()));

    return byVersion.entrySet().stream()
        .map(
            entry -> {
              List<MatchPredictionSnapshot> modelSnapshots = entry.getValue();
              List<MatchPredictionSnapshot> evaluated =
                  modelSnapshots.stream().filter(MatchPredictionSnapshot::isEvaluated).toList();
              int pending =
                  (int) modelSnapshots.stream().filter(snapshot -> !snapshot.isEvaluated()).count();
              return new ModelEvaluationReport(
                  seasonId,
                  provider,
                  entry.getKey(),
                  modelSnapshots.size(),
                  evaluated.size(),
                  pending,
                  newlyEvaluatedByVersion.getOrDefault(entry.getKey(), 0),
                  average(evaluated.stream().map(MatchPredictionSnapshot::getBrierScore).toList()),
                  average(evaluated.stream().map(MatchPredictionSnapshot::getLogLoss).toList()),
                  (int) evaluated.stream().filter(item -> item.getHomeGoalAbsoluteError() != null
                      && item.getAwayGoalAbsoluteError() != null).count(),
                  averageGoalError(evaluated), averagePoissonGoalLogLoss(evaluated), calibration(evaluated));
            })
        .sorted(Comparator.comparing(ModelEvaluationReport::modelVersion))
        .toList();
  }

  private BigDecimal averageGoalError(List<MatchPredictionSnapshot> evaluated) {
    List<BigDecimal> values = new ArrayList<>();
    for (MatchPredictionSnapshot item : evaluated) {
      if (item.getHomeGoalAbsoluteError() != null) values.add(item.getHomeGoalAbsoluteError());
      if (item.getAwayGoalAbsoluteError() != null) values.add(item.getAwayGoalAbsoluteError());
    }
    return average(values);
  }

  private BigDecimal averagePoissonGoalLogLoss(List<MatchPredictionSnapshot> evaluated) {
    List<BigDecimal> values = new ArrayList<>();
    for (MatchPredictionSnapshot item : evaluated) {
      if (item.getHomeGoalLogLoss() != null) values.add(item.getHomeGoalLogLoss());
      if (item.getAwayGoalLogLoss() != null) values.add(item.getAwayGoalLogLoss());
    }
    return average(values);
  }

  private List<CalibrationBucket> calibration(List<MatchPredictionSnapshot> evaluated) {
    List<CalibrationBucket> result = new ArrayList<>();
    for (int bucketIndex = 0; bucketIndex < CALIBRATION_BUCKET_COUNT; bucketIndex++) {
      final int selectedBucket = bucketIndex;
      List<MatchPredictionSnapshot> bucket =
          evaluated.stream()
              .filter(
                  snapshot ->
                      bucketIndex(
                              maxProbability(
                                  snapshot.getHomeWinProbability(),
                                  snapshot.getDrawProbability(),
                                  snapshot.getAwayWinProbability()))
                          == selectedBucket)
              .toList();
      if (bucket.isEmpty()) {
        continue;
      }

      BigDecimal confidenceTotal = BigDecimal.ZERO;
      int correctPredictions = 0;
      for (MatchPredictionSnapshot snapshot : bucket) {
        BigDecimal home = snapshot.getHomeWinProbability();
        BigDecimal draw = snapshot.getDrawProbability();
        BigDecimal away = snapshot.getAwayWinProbability();
        confidenceTotal = confidenceTotal.add(maxProbability(home, draw, away));
        if (predictedOutcome(home, draw, away).equals(snapshot.getActualOutcome())) {
          correctPredictions++;
        }
      }
      result.add(
          new CalibrationBucket(
              selectedBucket,
              confidenceTotal.divide(
                  BigDecimal.valueOf(bucket.size()), SCALE, RoundingMode.HALF_UP),
              BigDecimal.valueOf(correctPredictions)
                  .divide(BigDecimal.valueOf(bucket.size()), SCALE, RoundingMode.HALF_UP),
              bucket.size(),
              wilsonInterval(correctPredictions, bucket.size()).lowerBound(),
              wilsonInterval(correctPredictions, bucket.size()).upperBound()));
    }
    return List.copyOf(result);
  }

  private ConfidenceInterval wilsonInterval(int successes, int sampleSize) {
    if (sampleSize < 1 || successes < 0 || successes > sampleSize) {
      throw new IllegalArgumentException("Valid successes and positive sample size are required");
    }
    double z = 1.959963984540054;
    double n = sampleSize;
    double proportion = (double) successes / n;
    double zSquared = z * z;
    double denominator = 1.0 + zSquared / n;
    double center = (proportion + zSquared / (2.0 * n)) / denominator;
    double margin =
        z * Math.sqrt((proportion * (1.0 - proportion) / n)
            + (zSquared / (4.0 * n * n))) / denominator;
    return new ConfidenceInterval(
        BigDecimal.valueOf(Math.max(0.0, center - margin))
            .setScale(SCALE, RoundingMode.HALF_UP),
        BigDecimal.valueOf(Math.min(1.0, center + margin))
            .setScale(SCALE, RoundingMode.HALF_UP));
  }

  private record ConfidenceInterval(BigDecimal lowerBound, BigDecimal upperBound) {}

  private int bucketIndex(BigDecimal confidence) {
    return Math.min(confidence.multiply(BigDecimal.TEN).intValue(), CALIBRATION_BUCKET_COUNT - 1);
  }

  private BigDecimal maxProbability(BigDecimal home, BigDecimal draw, BigDecimal away) {
    return home.max(draw).max(away);
  }

  private String predictedOutcome(BigDecimal home, BigDecimal draw, BigDecimal away) {
    if (home.compareTo(draw) >= 0 && home.compareTo(away) >= 0) {
      return "HOME";
    }
    return draw.compareTo(away) >= 0 ? "DRAW" : "AWAY";
  }

  @Transactional(readOnly = true)
  public ModelComparisonReport compareSeasonModels(Long seasonId, Provider provider, int minimumSampleSize) {
    validate(seasonId, provider);
    if (minimumSampleSize < 1 || minimumSampleSize > 10000) {
      throw new IllegalArgumentException("minimumSampleSize must be between 1 and 10000");
    }

    Map<String, Map<Long, MatchPredictionSnapshot>> latestByModel = new java.util.TreeMap<>();
    for (MatchPredictionSnapshot snapshot : loadSnapshots(seasonId, provider)) {
      if (snapshot.getMatch().getId() == null) {
        continue;
      }
      latestByModel.computeIfAbsent(snapshot.getModelVersion(), ignored -> new HashMap<>())
          .merge(snapshot.getMatch().getId(), snapshot,
              (current, candidate) -> candidate.getComputedAt().isAfter(current.getComputedAt())
                  ? candidate : current);
    }
    latestByModel.values().forEach(modelSnapshots ->
        modelSnapshots.entrySet().removeIf(entry -> !entry.getValue().isEvaluated()));
    latestByModel.entrySet().removeIf(entry -> entry.getValue().isEmpty());

    if (latestByModel.size() < 2) {
      return new ModelComparisonReport(seasonId, provider, minimumSampleSize, 0,
          false, "At least two evaluated model versions are required", List.of());
    }

    java.util.Set<Long> commonMatchIds = new java.util.HashSet<>();
    boolean firstModel = true;
    for (Map<Long, MatchPredictionSnapshot> modelSnapshots : latestByModel.values()) {
      if (firstModel) {
        commonMatchIds.addAll(modelSnapshots.keySet());
        firstModel = false;
      } else {
        commonMatchIds.retainAll(modelSnapshots.keySet());
      }
    }

    List<ModelComparison> comparisons = new ArrayList<>();
    for (Map.Entry<String, Map<Long, MatchPredictionSnapshot>> entry : latestByModel.entrySet()) {
      List<MatchPredictionSnapshot> common = commonMatchIds.stream()
          .map(entry.getValue()::get)
          .filter(java.util.Objects::nonNull)
          .toList();
      List<MatchPredictionSnapshot> goalSnapshots = common.stream()
          .filter(item -> item.getHomeGoalAbsoluteError() != null
              && item.getAwayGoalAbsoluteError() != null
              && item.getHomeGoalLogLoss() != null
              && item.getAwayGoalLogLoss() != null)
          .toList();
      comparisons.add(new ModelComparison(
          entry.getKey(),
          common.size(),
          average(common.stream().map(MatchPredictionSnapshot::getBrierScore).toList()),
          average(common.stream().map(MatchPredictionSnapshot::getLogLoss).toList()),
          goalSnapshots.size(),
          averageGoalError(goalSnapshots),
          averagePoissonGoalLogLoss(goalSnapshots),
          common.size() >= minimumSampleSize,
          null, null, null, null));
    }

    comparisons = applyRanks(comparisons, minimumSampleSize);
    String reason = commonMatchIds.size() < minimumSampleSize
        ? "Common evaluated match sample is below the configured minimum"
        : null;
    return new ModelComparisonReport(seasonId, provider, minimumSampleSize,
        commonMatchIds.size(), reason == null, reason, List.copyOf(comparisons));
  }

  private List<ModelComparison> applyRanks(List<ModelComparison> source, int minimumSampleSize) {
    List<ModelComparison> result = new ArrayList<>();
    for (ModelComparison item : source) {
      boolean outcomeEligible = item.commonSampleSize() >= minimumSampleSize;
      boolean goalEligible = item.goalMetricSampleSize() >= minimumSampleSize;
      result.add(new ModelComparison(
          item.modelVersion(), item.commonSampleSize(), item.averageBrierScore(),
          item.averageLogLoss(), item.goalMetricSampleSize(), item.meanAbsoluteGoalError(),
          item.averagePoissonGoalLogLoss(), outcomeEligible,
          outcomeEligible ? rank(source, item, ModelMetric.BRIER, minimumSampleSize, false) : null,
          outcomeEligible ? rank(source, item, ModelMetric.LOG_LOSS, minimumSampleSize, false) : null,
          goalEligible ? rank(source, item, ModelMetric.GOAL_MAE, minimumSampleSize, true) : null,
          goalEligible ? rank(source, item, ModelMetric.POISSON_LOG_LOSS, minimumSampleSize, true) : null));
    }
    return List.copyOf(result);
  }

  private Integer rank(
      List<ModelComparison> models, ModelComparison selected, ModelMetric metric,
      int minimumSampleSize, boolean goalMetric) {
    BigDecimal selectedValue = metric.value(selected);
    if (selectedValue == null) return null;
    long better = models.stream()
        .filter(candidate -> (goalMetric
            ? candidate.goalMetricSampleSize() : candidate.commonSampleSize()) >= minimumSampleSize)
        .map(metric::value)
        .filter(java.util.Objects::nonNull)
        .filter(value -> value.compareTo(selectedValue) < 0)
        .count();
    return Math.toIntExact(better + 1);
  }

  private enum ModelMetric {
    BRIER(ModelComparison::averageBrierScore),
    LOG_LOSS(ModelComparison::averageLogLoss),
    GOAL_MAE(ModelComparison::meanAbsoluteGoalError),
    POISSON_LOG_LOSS(ModelComparison::averagePoissonGoalLogLoss);

    private final java.util.function.Function<ModelComparison, BigDecimal> extractor;

    ModelMetric(java.util.function.Function<ModelComparison, BigDecimal> extractor) {
      this.extractor = extractor;
    }

    private BigDecimal value(ModelComparison comparison) {
      return extractor.apply(comparison);
    }
  }

  public record ModelComparisonReport(
      Long seasonId, Provider provider, int minimumSampleSize, int commonMatchSampleSize,
      boolean selectionEligible, String reason, List<ModelComparison> models) {}

  public record ModelComparison(
      String modelVersion, int commonSampleSize, BigDecimal averageBrierScore,
      BigDecimal averageLogLoss, int goalMetricSampleSize, BigDecimal meanAbsoluteGoalError,
      BigDecimal averagePoissonGoalLogLoss, boolean meetsMinimumSampleSize,
      Integer brierRank, Integer logLossRank, Integer goalMaeRank, Integer poissonLogLossRank) {}

  @Transactional(readOnly = true)
  public List<TemporalBacktestReport> backtestSeasonModels(
      Long seasonId, Provider provider, BigDecimal trainingRatio, int minimumSampleSize) {
    validate(seasonId, provider);
    if (trainingRatio == null
        || trainingRatio.compareTo(new BigDecimal("0.50")) < 0
        || trainingRatio.compareTo(new BigDecimal("0.90")) > 0) {
      throw new IllegalArgumentException("trainingRatio must be between 0.50 and 0.90");
    }
    if (minimumSampleSize < 2 || minimumSampleSize > 10000) {
      throw new IllegalArgumentException("minimumSampleSize must be between 2 and 10000");
    }

    Map<String, Map<Long, MatchPredictionSnapshot>> latestByModel = new java.util.TreeMap<>();
    Map<String, Integer> excludedForTemporalLeakage = new HashMap<>();
    for (MatchPredictionSnapshot snapshot : loadSnapshots(seasonId, provider)) {
      Match match = snapshot.getMatch();
      if (match == null || match.getId() == null || match.getKickoffAt() == null) {
        continue;
      }
      if (!snapshot.getComputedAt().isBefore(match.getKickoffAt())) {
        excludedForTemporalLeakage.merge(snapshot.getModelVersion(), 1, Integer::sum);
        continue;
      }
      if (!snapshot.isEvaluated()) {
        continue;
      }
      latestByModel
          .computeIfAbsent(snapshot.getModelVersion(), ignored -> new HashMap<>())
          .merge(
              match.getId(),
              snapshot,
              (current, candidate) ->
                  candidate.getComputedAt().isAfter(current.getComputedAt())
                      ? candidate
                      : current);
    }

    return latestByModel.entrySet().stream()
        .map(
            entry -> {
              List<MatchPredictionSnapshot> ordered =
                  entry.getValue().values().stream()
                      .sorted(
                          Comparator.comparing(
                                  (MatchPredictionSnapshot item) ->
                                      item.getMatch().getKickoffAt())
                              .thenComparing(MatchPredictionSnapshot::getComputedAt))
                      .toList();
              int trainingCount =
                  (int) Math.floor(ordered.size() * trainingRatio.doubleValue());
              List<MatchPredictionSnapshot> training = ordered.subList(0, trainingCount);
              List<MatchPredictionSnapshot> holdout = ordered.subList(trainingCount, ordered.size());
              boolean eligible =
                  training.size() >= minimumSampleSize && holdout.size() >= minimumSampleSize;
              Instant cutoff =
                  training.isEmpty()
                      ? null
                      : training.get(training.size() - 1).getMatch().getKickoffAt();
              return new TemporalBacktestReport(
                  seasonId,
                  provider,
                  entry.getKey(),
                  trainingRatio,
                  minimumSampleSize,
                  training.size(),
                  holdout.size(),
                  excludedForTemporalLeakage.getOrDefault(entry.getKey(), 0),
                  cutoff,
                  eligible,
                  eligible ? "ELIGIBLE" : "INSUFFICIENT_DATA",
                  eligible
                      ? "Metrics are calculated on a strictly later holdout period"
                      : "Both chronological training and holdout periods must meet the minimum sample size",
                  eligible ? average(training.stream().map(MatchPredictionSnapshot::getBrierScore).toList()) : null,
                  eligible ? average(holdout.stream().map(MatchPredictionSnapshot::getBrierScore).toList()) : null,
                  eligible ? average(training.stream().map(MatchPredictionSnapshot::getLogLoss).toList()) : null,
                  eligible ? average(holdout.stream().map(MatchPredictionSnapshot::getLogLoss).toList()) : null,
                  eligible ? expectedCalibrationError(training) : null,
                  eligible ? expectedCalibrationError(holdout) : null);
            })
        .toList();
  }

  public record TemporalBacktestReport(
      Long seasonId,
      Provider provider,
      String modelVersion,
      BigDecimal trainingRatio,
      int minimumSampleSize,
      int trainingSampleSize,
      int holdoutSampleSize,
      int excludedForTemporalLeakage,
      Instant trainingCutoffAt,
      boolean selectionEligible,
      String status,
      String reason,
      BigDecimal trainingBrierScore,
      BigDecimal holdoutBrierScore,
      BigDecimal trainingLogLoss,
      BigDecimal holdoutLogLoss,
      BigDecimal trainingExpectedCalibrationError,
      BigDecimal holdoutExpectedCalibrationError) {}

  public List<ModelPerformanceMonitoringReport> monitorSeasonPerformance(
      Long seasonId,
      Provider provider,
      int windowSize,
      int minimumSampleSize,
      BigDecimal degradationThreshold) {
    validate(seasonId, provider);
    if (windowSize < 2 || windowSize > 500) {
      throw new IllegalArgumentException("windowSize must be between 2 and 500");
    }
    if (minimumSampleSize < 2 || minimumSampleSize > windowSize) {
      throw new IllegalArgumentException(
          "minimumSampleSize must be between 2 and windowSize");
    }
    if (degradationThreshold == null
        || degradationThreshold.compareTo(BigDecimal.ZERO) < 0
        || degradationThreshold.compareTo(BigDecimal.ONE) > 0) {
      throw new IllegalArgumentException(
          "degradationThreshold must be between 0 and 1");
    }

    Map<String, Map<Long, MatchPredictionSnapshot>> latestByModel = new java.util.TreeMap<>();
    for (MatchPredictionSnapshot snapshot : loadSnapshots(seasonId, provider)) {
      if (!snapshot.isEvaluated()
          || snapshot.getMatch().getId() == null
          || snapshot.getMatch().getKickoffAt() == null) {
        continue;
      }
      latestByModel
          .computeIfAbsent(snapshot.getModelVersion(), ignored -> new HashMap<>())
          .merge(
              snapshot.getMatch().getId(),
              snapshot,
              (current, candidate) ->
                  candidate.getComputedAt().isAfter(current.getComputedAt())
                      ? candidate
                      : current);
    }

    return latestByModel.entrySet().stream()
        .map(
            entry -> {
              List<MatchPredictionSnapshot> ordered =
                  entry.getValue().values().stream()
                      .sorted(
                          Comparator.comparing(
                                  (MatchPredictionSnapshot item) ->
                                      item.getMatch().getKickoffAt())
                              .thenComparing(MatchPredictionSnapshot::getComputedAt))
                      .toList();
              return monitorModelWindow(
                  seasonId,
                  provider,
                  entry.getKey(),
                  ordered,
                  windowSize,
                  minimumSampleSize,
                  degradationThreshold);
            })
        .toList();
  }

  private ModelPerformanceMonitoringReport monitorModelWindow(
      Long seasonId,
      Provider provider,
      String modelVersion,
      List<MatchPredictionSnapshot> ordered,
      int windowSize,
      int minimumSampleSize,
      BigDecimal degradationThreshold) {
    int currentEnd = ordered.size();
    int currentStart = Math.max(0, currentEnd - windowSize);
    int baselineEnd = currentStart;
    int baselineStart = Math.max(0, baselineEnd - windowSize);
    List<MatchPredictionSnapshot> current =
        ordered.subList(currentStart, currentEnd);
    List<MatchPredictionSnapshot> baseline =
        ordered.subList(baselineStart, baselineEnd);

    if (current.size() < minimumSampleSize || baseline.size() < minimumSampleSize) {
      return new ModelPerformanceMonitoringReport(
          seasonId,
          provider,
          modelVersion,
          windowSize,
          minimumSampleSize,
          baseline.size(),
          current.size(),
          "INSUFFICIENT_DATA",
          "Two chronological windows with the configured minimum sample are required",
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null);
    }

    BigDecimal baselineBrier =
        average(baseline.stream().map(MatchPredictionSnapshot::getBrierScore).toList());
    BigDecimal currentBrier =
        average(current.stream().map(MatchPredictionSnapshot::getBrierScore).toList());
    BigDecimal baselineLogLoss =
        average(baseline.stream().map(MatchPredictionSnapshot::getLogLoss).toList());
    BigDecimal currentLogLoss =
        average(current.stream().map(MatchPredictionSnapshot::getLogLoss).toList());
    BigDecimal baselineCalibrationError = expectedCalibrationError(baseline);
    BigDecimal currentCalibrationError = expectedCalibrationError(current);
    BigDecimal brierChange = relativeChange(baselineBrier, currentBrier);
    BigDecimal logLossChange = relativeChange(baselineLogLoss, currentLogLoss);
    boolean degrading =
        increasedFromZero(baselineBrier, currentBrier)
            || increasedFromZero(baselineLogLoss, currentLogLoss)
            || (brierChange != null && brierChange.compareTo(degradationThreshold) > 0)
            || (logLossChange != null && logLossChange.compareTo(degradationThreshold) > 0);
    boolean improving =
        brierChange != null
            && logLossChange != null
            && brierChange.compareTo(degradationThreshold.negate()) < 0
            && logLossChange.compareTo(degradationThreshold.negate()) < 0;
    String status = degrading ? "DEGRADING" : improving ? "IMPROVING" : "STABLE";
    String reason =
        degrading
            ? "At least one outcome metric degraded beyond the configured relative threshold"
            : improving
                ? "Both outcome metrics improved beyond the configured relative threshold"
                : "Outcome metrics remain within the configured relative threshold";

    return new ModelPerformanceMonitoringReport(
        seasonId,
        provider,
        modelVersion,
        windowSize,
        minimumSampleSize,
        baseline.size(),
        current.size(),
        status,
        reason,
        baselineBrier,
        currentBrier,
        brierChange,
        baselineLogLoss,
        currentLogLoss,
        logLossChange,
        baselineCalibrationError,
        currentCalibrationError);
  }

  private BigDecimal expectedCalibrationError(
      List<MatchPredictionSnapshot> evaluated) {
    BigDecimal weightedError = BigDecimal.ZERO;
    for (int bucketIndex = 0; bucketIndex < CALIBRATION_BUCKET_COUNT; bucketIndex++) {
      final int selectedBucket = bucketIndex;
      List<MatchPredictionSnapshot> bucket =
          evaluated.stream()
              .filter(
                  snapshot ->
                      bucketIndex(
                              maxProbability(
                                  snapshot.getHomeWinProbability(),
                                  snapshot.getDrawProbability(),
                                  snapshot.getAwayWinProbability()))
                          == selectedBucket)
              .toList();
      if (bucket.isEmpty()) {
        continue;
      }
      BigDecimal confidenceTotal = BigDecimal.ZERO;
      int correctPredictions = 0;
      for (MatchPredictionSnapshot snapshot : bucket) {
        BigDecimal home = snapshot.getHomeWinProbability();
        BigDecimal draw = snapshot.getDrawProbability();
        BigDecimal away = snapshot.getAwayWinProbability();
        confidenceTotal = confidenceTotal.add(maxProbability(home, draw, away));
        if (predictedOutcome(home, draw, away).equals(snapshot.getActualOutcome())) {
          correctPredictions++;
        }
      }
      BigDecimal averageConfidence =
          confidenceTotal.divide(
              BigDecimal.valueOf(bucket.size()), SCALE, RoundingMode.HALF_UP);
      BigDecimal observedAccuracy =
          BigDecimal.valueOf(correctPredictions)
              .divide(BigDecimal.valueOf(bucket.size()), SCALE, RoundingMode.HALF_UP);
      BigDecimal bucketWeight =
          BigDecimal.valueOf(bucket.size())
              .divide(BigDecimal.valueOf(evaluated.size()), SCALE, RoundingMode.HALF_UP);
      weightedError =
          weightedError.add(
              averageConfidence.subtract(observedAccuracy).abs().multiply(bucketWeight));
    }
    return weightedError.setScale(SCALE, RoundingMode.HALF_UP);
  }

  private BigDecimal relativeChange(BigDecimal baseline, BigDecimal current) {
    if (baseline.signum() == 0) {
      return current.signum() == 0
          ? BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP)
          : null;
    }
    return current
        .subtract(baseline)
        .divide(baseline, SCALE, RoundingMode.HALF_UP);
  }

  private boolean increasedFromZero(BigDecimal baseline, BigDecimal current) {
    return baseline.signum() == 0 && current.signum() > 0;
  }

  public record ModelPerformanceMonitoringReport(
      Long seasonId,
      Provider provider,
      String modelVersion,
      int configuredWindowSize,
      int minimumSampleSize,
      int baselineSampleSize,
      int currentSampleSize,
      String status,
      String reason,
      BigDecimal baselineBrierScore,
      BigDecimal currentBrierScore,
      BigDecimal relativeBrierChange,
      BigDecimal baselineLogLoss,
      BigDecimal currentLogLoss,
      BigDecimal relativeLogLossChange,
      BigDecimal baselineExpectedCalibrationError,
      BigDecimal currentExpectedCalibrationError) {}

  private BigDecimal average(List<BigDecimal> values) {
    return values.isEmpty()
        ? null
        : values.stream()
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .divide(BigDecimal.valueOf(values.size()), SCALE, RoundingMode.HALF_UP);
  }

  private void validate(Long seasonId, Provider provider) {
    if (seasonId == null || seasonId <= 0 || provider == null) {
      throw new IllegalArgumentException("Positive seasonId and provider are required");
    }
  }

  public record ModelEvaluationReport(
      Long seasonId,
      Provider provider,
      String modelVersion,
      int predictionSnapshots,
      int evaluatedSnapshots,
      int pendingSnapshots,
      int newlyEvaluatedSnapshots,
      BigDecimal averageBrierScore,
      BigDecimal averageLogLoss,
      int goalMetricSnapshots,
      BigDecimal meanAbsoluteGoalError,
      BigDecimal averagePoissonGoalLogLoss,
      List<CalibrationBucket> calibration) {}

  public record CalibrationBucket(
      int bucketIndex,
      BigDecimal averageConfidence,
      BigDecimal observedAccuracy,
      int sampleCount,
      BigDecimal accuracyConfidenceIntervalLower,
      BigDecimal accuracyConfidenceIntervalUpper) {}
}
