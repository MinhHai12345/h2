package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.analytics.domain.model.MatchPredictionSnapshot;
import com.h2football.module.analytics.domain.repository.MatchPredictionSnapshotRepository;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.match.domain.model.Match;
import com.h2football.module.match.domain.model.MatchStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ModelEvaluationApplicationServiceTest {
  private MatchPredictionSnapshotRepository snapshots;
  private ModelEvaluationApplicationService service;
  private Match match;

  @BeforeEach
  void setUp() {
    snapshots = mock(MatchPredictionSnapshotRepository.class);
    service =
        new ModelEvaluationApplicationService(
            snapshots,
            new ModelEvaluationCalculator(),
            Clock.fixed(Instant.parse("2026-01-10T00:00:00Z"), ZoneOffset.UTC));
    match = mock(Match.class);
    when(match.getId()).thenReturn(10L);
    when(match.getKickoffAt()).thenReturn(Instant.parse("2026-01-05T12:00:00Z"));
    when(match.getStatus()).thenReturn(MatchStatus.FINISHED);
    when(match.getHomeScore()).thenReturn(2);
    when(match.getAwayScore()).thenReturn(1);
  }

  @Test
  void evaluatesFinishedMatchAndBuildsCalibrationBucket() {
    MatchPredictionSnapshot snapshot = snapshot();
    when(snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
            5L, Provider.SOFASCORE))
        .thenReturn(List.of(snapshot));

    var report = service.evaluateSeason(5L, Provider.SOFASCORE).get(0);

    assertThat(report.evaluatedSnapshots()).isEqualTo(1);
    assertThat(report.newlyEvaluatedSnapshots()).isEqualTo(1);
    assertThat(report.averageBrierScore()).isEqualByComparingTo("0.1400000000");
    assertThat(report.averageLogLoss()).isEqualByComparingTo("0.35667494");
    assertThat(report.goalMetricSnapshots()).isEqualTo(1);
    assertThat(report.meanAbsoluteGoalError()).isEqualByComparingTo("0.35");
    assertThat(report.averagePoissonGoalLogLoss()).isNotNull().isPositive();
    assertThat(report.calibration()).hasSize(1);
    assertThat(report.calibration().get(0).bucketIndex()).isEqualTo(7);
    assertThat(report.calibration().get(0).observedAccuracy()).isEqualByComparingTo("1.00000000");
    assertThat(report.calibration().get(0).accuracyConfidenceIntervalLower())
        .isLessThan(report.calibration().get(0).observedAccuracy());
    assertThat(report.calibration().get(0).accuracyConfidenceIntervalUpper())
        .isEqualByComparingTo("1.00000000");
    assertThat(report.calibration().get(0).sampleCount()).isEqualTo(1);
    assertThat(snapshot.getActualOutcome()).isEqualTo("HOME");
  }

  @Test
  void leavesUnfinishedMatchesPending() {
    when(match.getStatus()).thenReturn(MatchStatus.NOT_STARTED);
    MatchPredictionSnapshot snapshot = snapshot();
    when(snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
            5L, Provider.SOFASCORE))
        .thenReturn(List.of(snapshot));

    var report = service.evaluateSeason(5L, Provider.SOFASCORE).get(0);

    assertThat(report.pendingSnapshots()).isEqualTo(1);
    assertThat(report.evaluatedSnapshots()).isZero();
    assertThat(snapshot.isEvaluated()).isFalse();
  }

  @Test
  void doesNotReevaluateAnUnchangedFinalResult() {
    MatchPredictionSnapshot snapshot = snapshot();
    snapshot.evaluate(
        2,
        1,
        new BigDecimal("0.14"),
        new BigDecimal("0.3566749439"),
        Instant.parse("2026-01-06T00:00:00Z"));
    when(snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
            5L, Provider.SOFASCORE))
        .thenReturn(List.of(snapshot));

    var report = service.evaluateSeason(5L, Provider.SOFASCORE).get(0);

    assertThat(report.newlyEvaluatedSnapshots()).isZero();
    assertThat(snapshot.getEvaluatedAt()).isEqualTo(Instant.parse("2026-01-06T00:00:00Z"));
  }

  @Test
  void comparesModelsOnlyOnTheSameEvaluatedMatchesAndRanksMetricsSeparately() {
    MatchPredictionSnapshot versionOne = evaluatedSnapshot("model-v1", "0.70", "0.20", "0.10",
        "1.50", "0.80", 2, 1);
    MatchPredictionSnapshot versionTwo = evaluatedSnapshot("model-v2", "0.60", "0.25", "0.15",
        "2.00", "1.00", 2, 1);
    MatchPredictionSnapshot extraVersionTwo = evaluatedSnapshot("model-v2", "0.60", "0.25", "0.15",
        "2.00", "1.00", 1, 0);
    Match secondMatch = mock(Match.class);
    when(secondMatch.getId()).thenReturn(11L);
    when(secondMatch.getKickoffAt()).thenReturn(Instant.parse("2026-01-06T12:00:00Z"));
    when(secondMatch.getStatus()).thenReturn(MatchStatus.FINISHED);
    when(secondMatch.getHomeScore()).thenReturn(1);
    when(secondMatch.getAwayScore()).thenReturn(0);
    MatchPredictionSnapshot modelTwoOnly = new MatchPredictionSnapshot(
        secondMatch, Provider.SOFASCORE, "model-v2", Instant.parse("2026-01-06T10:00:00Z"),
        new BigDecimal("0.60"), new BigDecimal("0.25"), new BigDecimal("0.15"),
        new BigDecimal("2.00"), new BigDecimal("1.00"));
    modelTwoOnly.evaluate(1, 0, new BigDecimal("0.20"), new BigDecimal("0.51"),
        new BigDecimal("1.0"), new BigDecimal("1.0"), new BigDecimal("1.2"),
        new BigDecimal("0.8"), Instant.parse("2026-01-07T00:00:00Z"));

    when(snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
        5L, Provider.SOFASCORE)).thenReturn(List.of(
            versionOne, versionTwo, modelTwoOnly));

    var report = service.compareSeasonModels(5L, Provider.SOFASCORE, 1);

    assertThat(report.commonMatchSampleSize()).isEqualTo(1);
    assertThat(report.selectionEligible()).isTrue();
    assertThat(report.models()).hasSize(2);
    assertThat(report.models()).extracting(
        ModelEvaluationApplicationService.ModelComparison::commonSampleSize)
        .containsOnly(1);
    assertThat(report.models()).filteredOn(item -> item.modelVersion().equals("model-v1"))
        .singleElement().satisfies(item -> {
          assertThat(item.brierRank()).isNotNull();
          assertThat(item.goalMaeRank()).isNotNull();
        });
  }

  @Test
  void doesNotMarkModelSelectionEligibleBelowMinimumCommonSampleSize() {
    MatchPredictionSnapshot versionOne = evaluatedSnapshot("model-v1", "0.70", "0.20", "0.10",
        "1.50", "0.80", 2, 1);
    MatchPredictionSnapshot versionTwo = evaluatedSnapshot("model-v2", "0.60", "0.25", "0.15",
        "2.00", "1.00", 2, 1);
    when(snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
        5L, Provider.SOFASCORE)).thenReturn(List.of(versionOne, versionTwo));

    var report = service.compareSeasonModels(5L, Provider.SOFASCORE, 30);

    assertThat(report.commonMatchSampleSize()).isEqualTo(1);
    assertThat(report.selectionEligible()).isFalse();
    assertThat(report.reason()).contains("below");
    assertThat(report.models()).allSatisfy(item -> {
      assertThat(item.brierRank()).isNull();
      assertThat(item.logLossRank()).isNull();
    });
  }

  @Test
  void requiresAtLeastTwoEvaluatedModelVersions() {
    MatchPredictionSnapshot only = evaluatedSnapshot("model-v1", "0.70", "0.20", "0.10",
        "1.50", "0.80", 2, 1);
    when(snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
        5L, Provider.SOFASCORE)).thenReturn(List.of(only));

    var report = service.compareSeasonModels(5L, Provider.SOFASCORE, 1);

    assertThat(report.selectionEligible()).isFalse();
    assertThat(report.reason()).contains("two evaluated model versions");
    assertThat(report.models()).isEmpty();
  }

  @Test
  void detectsPerformanceDegradationBetweenChronologicalWindows() {
    MatchPredictionSnapshot baselineOne =
        monitoringSnapshot(21L, "2026-01-01T12:00:00Z", true);
    MatchPredictionSnapshot baselineTwo =
        monitoringSnapshot(22L, "2026-01-02T12:00:00Z", true);
    MatchPredictionSnapshot currentOne =
        monitoringSnapshot(23L, "2026-01-03T12:00:00Z", false);
    MatchPredictionSnapshot currentTwo =
        monitoringSnapshot(24L, "2026-01-04T12:00:00Z", false);
    when(
            snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
                5L, Provider.SOFASCORE))
        .thenReturn(List.of(baselineOne, baselineTwo, currentOne, currentTwo));

    var report =
        service
            .monitorSeasonPerformance(
                5L, Provider.SOFASCORE, 2, 2, new BigDecimal("0.20"))
            .get(0);

    assertThat(report.status()).isEqualTo("DEGRADING");
    assertThat(report.baselineSampleSize()).isEqualTo(2);
    assertThat(report.currentSampleSize()).isEqualTo(2);
    assertThat(report.currentBrierScore())
        .isGreaterThan(report.baselineBrierScore());
    assertThat(report.relativeBrierChange()).isGreaterThan(new BigDecimal("0.20"));
    assertThat(report.currentExpectedCalibrationError())
        .isGreaterThan(report.baselineExpectedCalibrationError());
  }

  @Test
  void reportsInsufficientDataWhenTheBaselineWindowIsTooSmall() {
    List<MatchPredictionSnapshot> snapshotsForMonitoring =
        List.of(
            monitoringSnapshot(31L, "2026-01-01T12:00:00Z", true),
            monitoringSnapshot(32L, "2026-01-02T12:00:00Z", true),
            monitoringSnapshot(33L, "2026-01-03T12:00:00Z", false));
    when(
            snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
                5L, Provider.SOFASCORE))
        .thenReturn(snapshotsForMonitoring);

    var report =
        service
            .monitorSeasonPerformance(
                5L, Provider.SOFASCORE, 2, 2, new BigDecimal("0.20"))
            .get(0);

    assertThat(report.status()).isEqualTo("INSUFFICIENT_DATA");
    assertThat(report.baselineSampleSize()).isEqualTo(1);
    assertThat(report.currentSampleSize()).isEqualTo(2);
    assertThat(report.currentBrierScore()).isNull();
  }

  @Test
  void validatesMonitoringWindowAndThresholdConfiguration() {
    assertThatThrownBy(
            () ->
                service.monitorSeasonPerformance(
                    5L, Provider.SOFASCORE, 1, 1, new BigDecimal("0.20")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () ->
                service.monitorSeasonPerformance(
                    5L, Provider.SOFASCORE, 10, 11, new BigDecimal("0.20")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () ->
                service.monitorSeasonPerformance(
                    5L, Provider.SOFASCORE, 10, 5, new BigDecimal("1.01")))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private MatchPredictionSnapshot monitoringSnapshot(
      Long matchId, String kickoffAt, boolean correctlyPredicted) {
    Match monitoringMatch = mock(Match.class);
    Instant kickoff = Instant.parse(kickoffAt);
    when(monitoringMatch.getId()).thenReturn(matchId);
    when(monitoringMatch.getKickoffAt()).thenReturn(kickoff);
    String homeProbability = "0.80";
    String drawProbability = "0.10";
    String awayProbability = "0.10";
    int homeScore = correctlyPredicted ? 2 : 0;
    int awayScore = correctlyPredicted ? 0 : 1;
    MatchPredictionSnapshot result =
        new MatchPredictionSnapshot(
            monitoringMatch,
            Provider.SOFASCORE,
            "monitor-model-v1",
            kickoff.minusSeconds(3600),
            new BigDecimal(homeProbability),
            new BigDecimal(drawProbability),
            new BigDecimal(awayProbability));
    ModelEvaluationCalculator.EvaluationMetrics metrics =
        new ModelEvaluationCalculator()
            .calculate(
                new BigDecimal(homeProbability),
                new BigDecimal(drawProbability),
                new BigDecimal(awayProbability),
                homeScore,
                awayScore);
    result.evaluate(
        homeScore,
        awayScore,
        metrics.brierScore(),
        metrics.logLoss(),
        kickoff.plusSeconds(3600));
    return result;
  }

  @Test
  void backtestsOnStrictlyLaterMatchesAndExcludesPredictionsComputedAfterKickoff() {
    List<MatchPredictionSnapshot> source = new java.util.ArrayList<>();
    for (int index = 0; index < 6; index++) {
      source.add(temporalSnapshot(index + 1L, index, false));
    }
    source.add(temporalSnapshot(99L, 6, true));
    when(snapshots.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
        5L, Provider.SOFASCORE)).thenReturn(source);

    var report = service.backtestSeasonModels(
        5L, Provider.SOFASCORE, new BigDecimal("0.70"), 2).get(0);

    assertThat(report.trainingSampleSize()).isEqualTo(4);
    assertThat(report.holdoutSampleSize()).isEqualTo(2);
    assertThat(report.excludedForTemporalLeakage()).isEqualTo(1);
    assertThat(report.selectionEligible()).isTrue();
    assertThat(report.status()).isEqualTo("ELIGIBLE");
    assertThat(report.trainingCutoffAt())
        .isBefore(Instant.parse("2026-01-05T12:00:00Z"));
    assertThat(report.trainingBrierScore()).isNotNull();
    assertThat(report.holdoutBrierScore()).isNotNull();
  }

  @Test
  void temporalBacktestRequiresEnoughSamplesOnBothSidesOfCutoff() {
    List<MatchPredictionSnapshot> insufficientSource =
        List.of(temporalSnapshot(1L, 0, false), temporalSnapshot(2L, 1, false));
    doReturn(insufficientSource).when(snapshots)
        .findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
            5L, Provider.SOFASCORE);

    var report = service.backtestSeasonModels(
        5L, Provider.SOFASCORE, new BigDecimal("0.70"), 2).get(0);

    assertThat(report.selectionEligible()).isFalse();
    assertThat(report.status()).isEqualTo("INSUFFICIENT_DATA");
    assertThat(report.trainingBrierScore()).isNull();
    assertThat(report.holdoutBrierScore()).isNull();
  }

  @Test
  void validatesTemporalBacktestConfiguration() {
    assertThatThrownBy(() -> service.backtestSeasonModels(
        5L, Provider.SOFASCORE, new BigDecimal("0.40"), 2))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.backtestSeasonModels(
        5L, Provider.SOFASCORE, new BigDecimal("0.70"), 1))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private MatchPredictionSnapshot temporalSnapshot(
      Long matchId, int dayOffset, boolean computedAfterKickoff) {
    Instant kickoff = Instant.parse("2026-01-01T12:00:00Z").plusSeconds(dayOffset * 86400L);
    Match temporalMatch = mock(Match.class);
    when(temporalMatch.getId()).thenReturn(matchId);
    when(temporalMatch.getKickoffAt()).thenReturn(kickoff);
    Instant computedAt = computedAfterKickoff ? kickoff.plusSeconds(60) : kickoff.minusSeconds(3600);
    MatchPredictionSnapshot result = new MatchPredictionSnapshot(
        temporalMatch, Provider.SOFASCORE, "temporal-model-v1", computedAt,
        new BigDecimal("0.70"), new BigDecimal("0.20"), new BigDecimal("0.10"));
    result.evaluate(2, 1, new BigDecimal("0.14"), new BigDecimal("0.3566749439"),
        computedAt.plusSeconds(86400));
    return result;
  }

  private MatchPredictionSnapshot evaluatedSnapshot(
      String version, String homeProbability, String drawProbability, String awayProbability,
      String homeXg, String awayXg, int homeScore, int awayScore) {
    MatchPredictionSnapshot result = new MatchPredictionSnapshot(
        match, Provider.SOFASCORE, version, Instant.parse("2026-01-05T10:00:00Z"),
        new BigDecimal(homeProbability), new BigDecimal(drawProbability),
        new BigDecimal(awayProbability), new BigDecimal(homeXg), new BigDecimal(awayXg));
    var metrics = new ModelEvaluationCalculator().calculate(
        new BigDecimal(homeProbability), new BigDecimal(drawProbability),
        new BigDecimal(awayProbability), homeScore, awayScore);
    var homeGoals = new ModelEvaluationCalculator().calculateGoalMetrics(new BigDecimal(homeXg), homeScore);
    var awayGoals = new ModelEvaluationCalculator().calculateGoalMetrics(new BigDecimal(awayXg), awayScore);
    result.evaluate(homeScore, awayScore, metrics.brierScore(), metrics.logLoss(),
        homeGoals.absoluteError(), awayGoals.absoluteError(),
        homeGoals.poissonLogLoss(), awayGoals.poissonLogLoss(), Instant.parse("2026-01-06T00:00:00Z"));
    return result;
  }

  private MatchPredictionSnapshot snapshot() {
    return new MatchPredictionSnapshot(
        match,
        Provider.SOFASCORE,
        "poisson-ema-v1",
        Instant.parse("2026-01-05T10:00:00Z"),
        new BigDecimal("0.70"),
        new BigDecimal("0.20"),
        new BigDecimal("0.10"), new BigDecimal("1.50"), new BigDecimal("0.80"));
  }
}
