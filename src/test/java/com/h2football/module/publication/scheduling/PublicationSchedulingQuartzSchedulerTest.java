package com.h2football.module.publication.scheduling;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.Trigger;
import org.quartz.TriggerKey;

class PublicationSchedulingQuartzSchedulerTest {
  @Test
  void doesNotRegisterWhenDisabled() throws Exception {
    Scheduler scheduler = mock(Scheduler.class);

    new PublicationSchedulingQuartzScheduler(scheduler, false, "0 * * * * ?").register();

    verifyNoInteractions(scheduler);
  }

  @Test
  void registersRecoverableDispatchJobWhenEnabled() throws Exception {
    Scheduler scheduler = mock(Scheduler.class);
    when(scheduler.checkExists(any(JobKey.class))).thenReturn(false);

    new PublicationSchedulingQuartzScheduler(scheduler, true, "0 * * * * ?").register();

    verify(scheduler).scheduleJob(any(JobDetail.class), any(Trigger.class));
  }

  @Test
  void refreshesExistingJobAndTrigger() throws Exception {
    Scheduler scheduler = mock(Scheduler.class);
    when(scheduler.checkExists(any(JobKey.class))).thenReturn(true);
    when(scheduler.checkExists(any(TriggerKey.class))).thenReturn(true);

    new PublicationSchedulingQuartzScheduler(scheduler, true, "0 * * * * ?").register();

    verify(scheduler).addJob(any(JobDetail.class), eq(true), eq(true));
    verify(scheduler).rescheduleJob(any(TriggerKey.class), any(Trigger.class));
  }

  @Test
  void rejectsInvalidCronBeforeAccessingScheduler() {
    Scheduler scheduler = mock(Scheduler.class);

    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> new PublicationSchedulingQuartzScheduler(scheduler, true, "invalid").register())
        .isInstanceOf(IllegalStateException.class);
    verifyNoInteractions(scheduler);
  }
}
