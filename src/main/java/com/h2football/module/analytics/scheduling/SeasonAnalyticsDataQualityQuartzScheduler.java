package com.h2football.module.analytics.scheduling;

import java.util.List;
import java.util.stream.Collectors;
import org.quartz.CronScheduleBuilder;
import org.quartz.CronTrigger;
import org.quartz.JobBuilder;
import org.quartz.JobDataMap;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.TriggerBuilder;
import org.quartz.TriggerKey;
import org.springframework.stereotype.Component;

/** Registers the recurring data-quality Quartz job from application configuration. */
@Component
public class SeasonAnalyticsDataQualityQuartzScheduler {
  public static final String JOB_GROUP = "analytics-data-quality";
  public static final String JOB_NAME = "season-remediation";
  public static final String TRIGGER_NAME = "season-remediation-cron";

  private final Scheduler scheduler;
  private final SeasonAnalyticsDataQualityJobProperties properties;

  public SeasonAnalyticsDataQualityQuartzScheduler(
      Scheduler scheduler, SeasonAnalyticsDataQualityJobProperties properties) {
    this.scheduler = scheduler;
    this.properties = properties;
  }

  public void register() {
    if (!properties.isEnabled()) {
      return;
    }
    validateConfiguration();

    JobKey jobKey = JobKey.jobKey(JOB_NAME, JOB_GROUP);
    TriggerKey triggerKey = TriggerKey.triggerKey(TRIGGER_NAME, JOB_GROUP);
    JobDataMap data = new JobDataMap();
    data.put(
        SeasonAnalyticsDataQualityQuartzJob.SEASON_IDS,
        properties.getSeasonIds().stream().map(String::valueOf).collect(Collectors.joining(",")));
    data.put(SeasonAnalyticsDataQualityQuartzJob.LIMIT, properties.getLimit());
    data.put(SeasonAnalyticsDataQualityQuartzJob.DRY_RUN, properties.isDryRun());

    JobDetail detail =
        JobBuilder.newJob(SeasonAnalyticsDataQualityQuartzJob.class)
            .withIdentity(jobKey)
            .usingJobData(data)
            .requestRecovery(true)
            .storeDurably()
            .build();
    CronTrigger trigger =
        TriggerBuilder.newTrigger()
            .withIdentity(triggerKey)
            .forJob(jobKey)
            .withSchedule(
                CronScheduleBuilder.cronSchedule(properties.getCron())
                    .withMisfireHandlingInstructionDoNothing())
            .build();

    try {
      if (scheduler.checkExists(jobKey)) {
        scheduler.addJob(detail, true, true);
        if (scheduler.checkExists(triggerKey)) {
          scheduler.rescheduleJob(triggerKey, trigger);
        } else {
          scheduler.scheduleJob(trigger);
        }
      } else {
        scheduler.scheduleJob(detail, trigger);
      }
      if (properties.isRunOnStartup()) {
        scheduler.triggerJob(jobKey);
      }
    } catch (SchedulerException exception) {
      throw new IllegalStateException(
          "Unable to register season data-quality Quartz job", exception);
    }
  }

  private void validateConfiguration() {
    List<Long> seasonIds = properties.getSeasonIds();
    if (seasonIds.isEmpty() || seasonIds.stream().anyMatch(id -> id == null || id <= 0)) {
      throw new IllegalStateException(
          "app.analytics.data-quality.job.season-ids must contain positive season identifiers");
    }
    if (properties.getLimit() < 1 || properties.getLimit() > 500) {
      throw new IllegalStateException(
          "app.analytics.data-quality.job.limit must be between 1 and 500");
    }
    if (!org.quartz.CronExpression.isValidExpression(properties.getCron())) {
      throw new IllegalStateException("Invalid analytics data-quality Quartz cron expression");
    }
  }
}
