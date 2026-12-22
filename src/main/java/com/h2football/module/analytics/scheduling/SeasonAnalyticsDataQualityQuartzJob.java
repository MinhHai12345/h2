package com.h2football.module.analytics.scheduling;

import com.h2football.module.analytics.application.SeasonDataQualityExecutionApplicationService;
import java.util.Arrays;
import java.util.List;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.quartz.QuartzJobBean;

/** Executes configured season data-quality remediation batches sequentially. */
@DisallowConcurrentExecution
public class SeasonAnalyticsDataQualityQuartzJob extends QuartzJobBean {
  public static final String SEASON_IDS = "seasonIds";
  public static final String LIMIT = "limit";
  public static final String DRY_RUN = "dryRun";

  private static final Logger log =
      LoggerFactory.getLogger(SeasonAnalyticsDataQualityQuartzJob.class);

  private final SeasonDataQualityExecutionApplicationService executions;

  public SeasonAnalyticsDataQualityQuartzJob(
      SeasonDataQualityExecutionApplicationService executions) {
    this.executions = executions;
  }

  @Override
  protected void executeInternal(JobExecutionContext context) throws JobExecutionException {
    JobDataMap parameters = context.getMergedJobDataMap();
    List<Long> seasonIds = parseSeasonIds(parameters.getString(SEASON_IDS));
    int limit = parameters.getInt(LIMIT);
    boolean dryRun = parameters.getBoolean(DRY_RUN);

    var results = executions.executeScheduledBatch(seasonIds, limit, dryRun);
    int completed =
        (int) results.stream().filter(item -> "COMPLETED".equals(item.status())).count();
    int partial =
        (int) results.stream().filter(item -> "PARTIAL_FAILURE".equals(item.status())).count();
    int failed = (int) results.stream().filter(item -> "FAILED".equals(item.status())).count();

    log.info(
        "Season data-quality scheduled run persisted: seasonCount={}, completed={}, partialFailure={}, failed={}, dryRun={}",
        results.size(),
        completed,
        partial,
        failed,
        dryRun);
    if (completed + partial == 0 && failed > 0) {
      throw new JobExecutionException(
          "Data-quality remediation failed for all configured seasons", false);
    }
  }

  private List<Long> parseSeasonIds(String configuredSeasonIds) throws JobExecutionException {
    if (configuredSeasonIds == null || configuredSeasonIds.isBlank()) {
      throw new JobExecutionException("No season identifiers configured for data-quality job");
    }
    try {
      List<Long> seasonIds =
          Arrays.stream(configuredSeasonIds.split(","))
              .map(String::trim)
              .filter(value -> !value.isEmpty())
              .map(Long::parseLong)
              .distinct()
              .toList();
      if (seasonIds.isEmpty() || seasonIds.stream().anyMatch(id -> id <= 0)) {
        throw new IllegalArgumentException("Season identifiers must be positive");
      }
      return seasonIds;
    } catch (RuntimeException exception) {
      throw new JobExecutionException(
          "Invalid seasonIds configured for data-quality job", exception);
    }
  }
}
