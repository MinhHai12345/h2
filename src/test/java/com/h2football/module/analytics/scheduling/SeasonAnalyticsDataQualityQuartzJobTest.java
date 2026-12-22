package com.h2football.module.analytics.scheduling;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.analytics.application.SeasonDataQualityExecutionApplicationService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

class SeasonAnalyticsDataQualityQuartzJobTest {
  @Test
  void delegatesConfiguredUniqueSeasonsToPersistentExecutionService() throws Exception {
    var executions = mock(SeasonDataQualityExecutionApplicationService.class);
    var job = new TestableJob(executions);
    when(executions.executeScheduledBatch(List.of(10L, 20L), 100, true))
        .thenReturn(List.of(response("COMPLETED"), response("FAILED")));

    job.run(context("10,20,10", 100, true));

    verify(executions).executeScheduledBatch(List.of(10L, 20L), 100, true);
  }

  @Test
  void failsWhenNoSeasonIdentifiersAreConfigured() {
    var job = new TestableJob(mock(SeasonDataQualityExecutionApplicationService.class));
    assertThatThrownBy(() -> job.run(context("", 100, true)))
        .isInstanceOf(JobExecutionException.class);
  }

  @Test
  void failsWhenEveryConfiguredSeasonFails() {
    var executions = mock(SeasonDataQualityExecutionApplicationService.class);
    when(executions.executeScheduledBatch(List.of(10L), 100, false))
        .thenReturn(List.of(response("FAILED")));
    var job = new TestableJob(executions);

    assertThatThrownBy(() -> job.run(context("10", 100, false)))
        .isInstanceOf(JobExecutionException.class);
  }

  private SeasonDataQualityExecutionApplicationService.ExecutionResponse response(String status) {
    return new SeasonDataQualityExecutionApplicationService.ExecutionResponse(
        1L,
        "group",
        10L,
        "SOFASCORE",
        status,
        true,
        100,
        1,
        null,
        java.time.Instant.now(),
        java.time.Instant.now(),
        0,
        0,
        0,
        0,
        0,
        0,
        0,
        null,
        null);
  }

  private JobExecutionContext context(String ids, int limit, boolean dryRun) {
    JobExecutionContext context = mock(JobExecutionContext.class);
    when(context.getMergedJobDataMap())
        .thenReturn(
            new JobDataMap(
                Map.of(
                    SeasonAnalyticsDataQualityQuartzJob.SEASON_IDS,
                    ids,
                    SeasonAnalyticsDataQualityQuartzJob.LIMIT,
                    limit,
                    SeasonAnalyticsDataQualityQuartzJob.DRY_RUN,
                    dryRun)));
    return context;
  }

  private static class TestableJob extends SeasonAnalyticsDataQualityQuartzJob {
    TestableJob(SeasonDataQualityExecutionApplicationService executions) {
      super(executions);
    }

    void run(JobExecutionContext context) throws JobExecutionException {
      executeInternal(context);
    }
  }
}
