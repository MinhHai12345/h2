package com.h2football.module.analytics.scheduling;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.Trigger;
import org.quartz.TriggerKey;

class SeasonAnalyticsDataQualityQuartzSchedulerTest {
  @Test
  void doesNotRegisterWhenDisabled() throws Exception {
    Scheduler scheduler = mock(Scheduler.class);
    SeasonAnalyticsDataQualityJobProperties properties = properties();
    properties.setEnabled(false);

    new SeasonAnalyticsDataQualityQuartzScheduler(scheduler, properties).register();

    verifyNoInteractions(scheduler);
  }

  @Test
  void registersRecoverableCronJobAndStartupExecutionWhenEnabled() throws Exception {
    Scheduler scheduler = mock(Scheduler.class);
    when(scheduler.checkExists(any(JobKey.class))).thenReturn(false);
    SeasonAnalyticsDataQualityJobProperties properties = properties();
    properties.setEnabled(true);
    properties.setRunOnStartup(true);

    new SeasonAnalyticsDataQualityQuartzScheduler(scheduler, properties).register();

    verify(scheduler).scheduleJob(any(JobDetail.class), any(Trigger.class));
    verify(scheduler).triggerJob(any(JobKey.class));
  }

  @Test
  void refreshesExistingJobAndCronTrigger() throws Exception {
    Scheduler scheduler = mock(Scheduler.class);
    when(scheduler.checkExists(any(JobKey.class))).thenReturn(true);
    when(scheduler.checkExists(any(TriggerKey.class))).thenReturn(true);
    SeasonAnalyticsDataQualityJobProperties properties = properties();
    properties.setEnabled(true);

    new SeasonAnalyticsDataQualityQuartzScheduler(scheduler, properties).register();

    verify(scheduler).addJob(any(JobDetail.class), eq(true), eq(true));
    verify(scheduler).rescheduleJob(any(TriggerKey.class), any(Trigger.class));
  }

  @Test
  void rejectsEnabledConfigurationWithoutSeasonIds() {
    Scheduler scheduler = mock(Scheduler.class);
    SeasonAnalyticsDataQualityJobProperties properties = properties();
    properties.setEnabled(true);
    properties.setSeasonIds(java.util.List.of());

    assertThatThrownBy(
            () -> new SeasonAnalyticsDataQualityQuartzScheduler(scheduler, properties).register())
        .isInstanceOf(IllegalStateException.class);
    verifyNoInteractions(scheduler);
  }

  private SeasonAnalyticsDataQualityJobProperties properties() {
    SeasonAnalyticsDataQualityJobProperties properties =
        new SeasonAnalyticsDataQualityJobProperties();
    properties.setEnabled(true);
    properties.setSeasonIds(java.util.List.of(10L, 20L));
    properties.setCron("0 30 3 * * ?");
    properties.setLimit(100);
    properties.setDryRun(true);
    return properties;
  }
}
