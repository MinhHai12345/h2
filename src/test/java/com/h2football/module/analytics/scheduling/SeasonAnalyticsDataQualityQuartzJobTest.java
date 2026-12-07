package com.h2football.module.analytics.scheduling;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityRemediationApplicationService;
import com.h2football.module.identity.domain.model.Provider;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

class SeasonAnalyticsDataQualityQuartzJobTest {
  @Test
  void processesConfiguredSeasonsAndContinuesAfterOneSeasonFails() throws Exception {
    var remediation = mock(SeasonAnalyticsDataQualityRemediationApplicationService.class);
    var job = new TestableJob(remediation);
    JobExecutionContext context = context("10,20,10", 100, true);

    when(remediation.remediate(10L, Provider.SOFASCORE, 100, true))
        .thenReturn(result());
    when(remediation.remediate(20L, Provider.SOFASCORE, 100, true))
        .thenThrow(new IllegalStateException("temporary failure"));

    job.run(context);

    verify(remediation).remediate(10L, Provider.SOFASCORE, 100, true);
    verify(remediation).remediate(20L, Provider.SOFASCORE, 100, true);
  }

  @Test
  void failsWhenNoSeasonIdentifiersAreConfigured() {
    var job = new TestableJob(mock(SeasonAnalyticsDataQualityRemediationApplicationService.class));
    assertThatThrownBy(() -> job.run(context("", 100, true)))
        .isInstanceOf(JobExecutionException.class);
  }

  @Test
  void failsWhenEveryConfiguredSeasonFails() {
    var remediation = mock(SeasonAnalyticsDataQualityRemediationApplicationService.class);
    when(remediation.remediate(10L, Provider.SOFASCORE, 100, false))
        .thenThrow(new IllegalStateException("failed"));
    var job = new TestableJob(remediation);

    assertThatThrownBy(() -> job.run(context("10", 100, false)))
        .isInstanceOf(JobExecutionException.class);
  }

  private JobExecutionContext context(String ids, int limit, boolean dryRun) {
    JobExecutionContext context = mock(JobExecutionContext.class);
    when(context.getMergedJobDataMap()).thenReturn(new JobDataMap(
        Map.of(SeasonAnalyticsDataQualityQuartzJob.SEASON_IDS, ids,
            SeasonAnalyticsDataQualityQuartzJob.LIMIT, limit,
            SeasonAnalyticsDataQualityQuartzJob.DRY_RUN, dryRun)));
    return context;
  }

  private SeasonAnalyticsDataQualityRemediationApplicationService.RemediationResult result() {
    return new SeasonAnalyticsDataQualityRemediationApplicationService.RemediationResult(
        10L, Provider.SOFASCORE, true, java.time.Instant.now(),
        0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, java.util.List.of(), java.util.List.of());
  }

  private static class TestableJob extends SeasonAnalyticsDataQualityQuartzJob {
    TestableJob(SeasonAnalyticsDataQualityRemediationApplicationService remediation) {
      super(remediation);
    }

    void run(JobExecutionContext context) throws JobExecutionException {
      executeInternal(context);
    }
  }
}
