package com.h2football.module.analytics.scheduling;

import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityRemediationApplicationService;
import com.h2football.module.identity.domain.model.Provider;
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

  private final SeasonAnalyticsDataQualityRemediationApplicationService remediation;

  public SeasonAnalyticsDataQualityQuartzJob(
      SeasonAnalyticsDataQualityRemediationApplicationService remediation) {
    this.remediation = remediation;
  }

  @Override
  protected void executeInternal(JobExecutionContext context) throws JobExecutionException {
    JobDataMap parameters = context.getMergedJobDataMap();
    List<Long> seasonIds = parseSeasonIds(parameters.getString(SEASON_IDS));
    int limit = parameters.getInt(LIMIT);
    boolean dryRun = parameters.getBoolean(DRY_RUN);
    int succeeded = 0;
    int failed = 0;

    for (Long seasonId : seasonIds) {
      try {
        var result = remediation.remediate(seasonId, Provider.SOFASCORE, limit, dryRun);
        succeeded++;
        log.info(
            "Season data-quality remediation completed: seasonId={}, dryRun={}, statisticsSynced={}, analyticsReady={}, analyticsFailed={}",
            seasonId,
            dryRun,
            result.statisticsMatchesSynchronized(),
            result.analyticsReady(),
            result.analyticsFailed());
      } catch (RuntimeException exception) {
        failed++;
        log.error(
            "Season data-quality remediation failed: seasonId={}, dryRun={}",
            seasonId,
            dryRun,
            exception);
      }
    }

    log.info(
        "Season data-quality scheduled run finished: seasonCount={}, succeeded={}, failed={}, dryRun={}",
        seasonIds.size(),
        succeeded,
        failed,
        dryRun);
    if (succeeded == 0 && failed > 0) {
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
      throw new JobExecutionException("Invalid seasonIds configured for data-quality job", exception);
    }
  }
}
