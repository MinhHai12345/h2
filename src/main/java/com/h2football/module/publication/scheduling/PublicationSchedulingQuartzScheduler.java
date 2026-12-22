package com.h2football.module.publication.scheduling;

import jakarta.annotation.PostConstruct;
import org.quartz.CronScheduleBuilder;
import org.quartz.CronTrigger;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.TriggerBuilder;
import org.quartz.TriggerKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Registers the publication dispatch job when scheduling is explicitly enabled. */
@Component
public class PublicationSchedulingQuartzScheduler {
  static final String JOB_GROUP = "social-publication";
  static final String JOB_NAME = "dispatch-due-publications";
  static final String TRIGGER_NAME = "dispatch-due-publications-minute";

  private final Scheduler scheduler;
  private final boolean enabled;
  private final String cron;

  public PublicationSchedulingQuartzScheduler(
      Scheduler scheduler,
      @Value("${app.social.publication.scheduler.enabled:false}") boolean enabled,
      @Value("${app.social.publication.scheduler.cron:0 * * * * ?}") String cron) {
    this.scheduler = scheduler;
    this.enabled = enabled;
    this.cron = cron;
  }

  @PostConstruct
  public void register() {
    if (!enabled) {
      return;
    }
    if (!org.quartz.CronExpression.isValidExpression(cron)) {
      throw new IllegalStateException("Invalid publication scheduler Quartz cron expression");
    }
    JobKey jobKey = JobKey.jobKey(JOB_NAME, JOB_GROUP);
    TriggerKey triggerKey = TriggerKey.triggerKey(TRIGGER_NAME, JOB_GROUP);
    JobDetail detail =
        JobBuilder.newJob(PublicationSchedulingQuartzJob.class)
            .withIdentity(jobKey)
            .requestRecovery(true)
            .storeDurably()
            .build();
    CronTrigger trigger =
        TriggerBuilder.newTrigger()
            .withIdentity(triggerKey)
            .forJob(jobKey)
            .withSchedule(
                CronScheduleBuilder.cronSchedule(cron).withMisfireHandlingInstructionDoNothing())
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
    } catch (SchedulerException exception) {
      throw new IllegalStateException("Unable to register publication Quartz job", exception);
    }
  }
}
