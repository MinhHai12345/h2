package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.SeasonDataQualityExecution;
import com.h2football.module.analytics.domain.model.SeasonDataQualityExecutionStatus;
import com.h2football.module.analytics.domain.repository.SeasonDataQualityExecutionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SeasonDataQualityTrendApplicationService {
  private static final int MAX_DAYS = 365;
  private static final int MAX_EXECUTIONS = 500;

  private final SeasonDataQualityExecutionRepository executions;
  private final Clock clock;

  public SeasonDataQualityTrendApplicationService(
      SeasonDataQualityExecutionRepository executions, Clock clock) {
    this.executions = executions;
    this.clock = clock;
  }

  public TrendReport getTrend(Long seasonId, int days) {
    if (seasonId == null || seasonId <= 0) {
      throw new IllegalArgumentException("Positive seasonId is required");
    }
    if (days < 1 || days > MAX_DAYS) {
      throw new IllegalArgumentException("days must be between 1 and " + MAX_DAYS);
    }

    Instant to = Instant.now(clock);
    Instant from = to.minus(days, ChronoUnit.DAYS);
    List<SeasonDataQualityExecution> fetched =
        executions
            .findTop501BySeasonIdAndStartedAtGreaterThanEqualAndStartedAtLessThanOrderByStartedAtDesc(
                seasonId, from, to);
    boolean truncated = fetched.size() > MAX_EXECUTIONS;
    List<SeasonDataQualityExecution> rows =
        new ArrayList<>(truncated ? fetched.subList(0, MAX_EXECUTIONS) : fetched);
    rows.sort(Comparator.comparing(SeasonDataQualityExecution::getStartedAt));

    Map<LocalDate, DailyAccumulator> daily = new TreeMap<>();
    for (SeasonDataQualityExecution execution : rows) {
      LocalDate date = execution.getStartedAt().atZone(ZoneOffset.UTC).toLocalDate();
      daily.computeIfAbsent(date, ignored -> new DailyAccumulator()).add(execution);
    }

    List<DailyTrendPoint> points = new ArrayList<>();
    daily.forEach((date, accumulator) -> points.add(accumulator.toPoint(date)));
    DailyTrendPoint first = points.isEmpty() ? null : points.get(0);
    DailyTrendPoint latest = points.isEmpty() ? null : points.get(points.size() - 1);
    return new TrendReport(
        seasonId,
        days,
        from,
        to,
        rows.size(),
        MAX_EXECUTIONS,
        truncated,
        first,
        latest,
        points,
        Instant.now(clock));
  }

  private static BigDecimal percentage(long numerator, long denominator) {
    if (denominator == 0) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    return BigDecimal.valueOf(numerator)
        .multiply(BigDecimal.valueOf(100))
        .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
  }

  public record TrendReport(
      Long seasonId,
      int requestedDays,
      Instant from,
      Instant to,
      int sampledExecutions,
      int sampleLimit,
      boolean truncated,
      DailyTrendPoint firstDay,
      DailyTrendPoint latestDay,
      List<DailyTrendPoint> daily,
      Instant generatedAt) {}

  public record DailyTrendPoint(
      LocalDate date,
      int executions,
      int completed,
      int partialFailure,
      int failed,
      int dryRunExecutions,
      int executedRuns,
      int statisticsCandidates,
      int statisticsSynchronized,
      int statisticsFailed,
      BigDecimal statisticsSyncRatePercent,
      int analyticsCandidates,
      int analyticsReady,
      int analyticsInsufficient,
      int analyticsFailed,
      BigDecimal analyticsReadyRatePercent,
      BigDecimal averageDurationSeconds) {}

  private static final class DailyAccumulator {
    private int executions;
    private int completed;
    private int partialFailure;
    private int failed;
    private int dryRunExecutions;
    private int executedRuns;
    private long statisticsCandidates;
    private long statisticsSynchronized;
    private long statisticsFailed;
    private long analyticsCandidates;
    private long analyticsReady;
    private long analyticsInsufficient;
    private long analyticsFailed;
    private long durationMillis;
    private int durationCount;

    private void add(SeasonDataQualityExecution item) {
      executions++;
      if (item.getStatus() == SeasonDataQualityExecutionStatus.COMPLETED) completed++;
      if (item.getStatus() == SeasonDataQualityExecutionStatus.PARTIAL_FAILURE) partialFailure++;
      if (item.getStatus() == SeasonDataQualityExecutionStatus.FAILED) failed++;
      if (item.isDryRun()) {
        dryRunExecutions++;
      } else {
        executedRuns++;
        statisticsCandidates += item.getStatisticsCandidates();
        statisticsSynchronized += item.getStatisticsSynchronized();
        statisticsFailed += item.getStatisticsFailed();
        analyticsCandidates += item.getAnalyticsCandidates();
        analyticsReady += item.getAnalyticsReady();
        analyticsInsufficient += item.getAnalyticsInsufficient();
        analyticsFailed += item.getAnalyticsFailed();
      }
      if (item.getStartedAt() != null && item.getCompletedAt() != null) {
        long duration = ChronoUnit.MILLIS.between(item.getStartedAt(), item.getCompletedAt());
        if (duration >= 0) {
          durationMillis += duration;
          durationCount++;
        }
      }
    }

    private DailyTrendPoint toPoint(LocalDate date) {
      return new DailyTrendPoint(
          date,
          executions,
          completed,
          partialFailure,
          failed,
          dryRunExecutions,
          executedRuns,
          Math.toIntExact(statisticsCandidates),
          Math.toIntExact(statisticsSynchronized),
          Math.toIntExact(statisticsFailed),
          percentage(statisticsSynchronized, statisticsCandidates),
          Math.toIntExact(analyticsCandidates),
          Math.toIntExact(analyticsReady),
          Math.toIntExact(analyticsInsufficient),
          Math.toIntExact(analyticsFailed),
          percentage(analyticsReady, analyticsCandidates),
          durationCount == 0
              ? null
              : BigDecimal.valueOf(durationMillis)
                  .divide(BigDecimal.valueOf(durationCount * 1000L), 2, RoundingMode.HALF_UP));
    }
  }
}
