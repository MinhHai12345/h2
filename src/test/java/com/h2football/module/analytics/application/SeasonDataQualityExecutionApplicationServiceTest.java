package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.h2football.module.analytics.domain.model.SeasonDataQualityExecution;
import com.h2football.module.analytics.domain.model.SeasonDataQualityExecutionStatus;
import com.h2football.module.analytics.domain.repository.SeasonDataQualityExecutionRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class SeasonDataQualityExecutionApplicationServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");
  private SeasonDataQualityExecutionRepository repository;
  private SeasonAnalyticsDataQualityRemediationApplicationService remediation;
  private SeasonDataQualitySnapshotApplicationService snapshots;
  private SeasonDataQualityExecutionApplicationService service;

  @BeforeEach
  void setUp() {
    repository = mock(SeasonDataQualityExecutionRepository.class);
    remediation = mock(SeasonAnalyticsDataQualityRemediationApplicationService.class);
    snapshots = mock(SeasonDataQualitySnapshotApplicationService.class);
    service =
        new SeasonDataQualityExecutionApplicationService(
            repository,
            remediation,
            snapshots,
            new ObjectMapper().findAndRegisterModules(),
            Clock.fixed(NOW, ZoneOffset.UTC));
    when(repository.saveAndFlush(any()))
        .thenAnswer(
            invocation -> {
              SeasonDataQualityExecution row = invocation.getArgument(0);
              ReflectionTestUtils.setField(row, "id", 1L);
              return row;
            });
    when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
  }

  @Test
  void persistsSuccessfulExecutionAndCapturesCoverageSnapshot() {
    when(remediation.remediate(12L, Provider.SOFASCORE, 100, true)).thenReturn(result(0));
    var rows = service.executeScheduledBatch(List.of(12L), 100, true);
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).status()).isEqualTo("COMPLETED");
    assertThat(rows.get(0).resultPayload()).contains("\"analyticsCandidatesFound\":1");
    verify(repository).saveAndFlush(any(SeasonDataQualityExecution.class));
    verify(repository).save(any(SeasonDataQualityExecution.class));
    verify(snapshots).capture(1L, 12L, Provider.SOFASCORE);
  }

  @Test
  void persistsPartialFailureAndAllowsBoundedRetry() {
    when(remediation.remediate(12L, Provider.SOFASCORE, 100, false)).thenReturn(result(1));
    var initial = service.executeScheduledBatch(List.of(12L), 100, false).get(0);
    assertThat(initial.status()).isEqualTo("PARTIAL_FAILURE");

    SeasonDataQualityExecution failed =
        new SeasonDataQualityExecution(
            initial.executionGroupId(), 12L, Provider.SOFASCORE, false, 100, 1, null, NOW);
    failed.fail("provider timeout", NOW);
    ReflectionTestUtils.setField(failed, "id", initial.id());
    when(repository.findById(initial.id())).thenReturn(Optional.of(failed));
    when(repository.countByRetryOfExecutionId(initial.id())).thenReturn(0L);
    when(remediation.remediate(12L, Provider.SOFASCORE, 100, false)).thenReturn(result(0));

    var retry = service.retry(initial.id());
    assertThat(retry.retryOfExecutionId()).isEqualTo(initial.id());
    assertThat(retry.attemptNumber()).isEqualTo(2);
    assertThat(retry.status()).isEqualTo("COMPLETED");
    verify(snapshots, times(2)).capture(1L, 12L, Provider.SOFASCORE);
  }

  @Test
  void rejectsRetryOfSuccessfulExecutionAndExhaustedRetryBudget() {
    SeasonDataQualityExecution completed =
        new SeasonDataQualityExecution("group", 12L, Provider.SOFASCORE, true, 100, 1, null, NOW);
    completed.complete(SeasonDataQualityExecutionStatus.COMPLETED, 0, 0, 0, 0, 0, 0, 0, "{}", NOW);
    when(repository.findById(1L)).thenReturn(Optional.of(completed));
    assertThatThrownBy(() -> service.retry(1L)).isInstanceOf(IllegalStateException.class);

    SeasonDataQualityExecution failed =
        new SeasonDataQualityExecution("group", 12L, Provider.SOFASCORE, true, 100, 1, null, NOW);
    failed.fail("failed", NOW);
    ReflectionTestUtils.setField(failed, "id", 2L);
    when(repository.findById(2L)).thenReturn(Optional.of(failed));
    when(repository.countByRetryOfExecutionId(2L)).thenReturn(3L);
    assertThatThrownBy(() -> service.retry(2L)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void isolatesSeasonFailuresAndContinuesBatch() {
    when(remediation.remediate(12L, Provider.SOFASCORE, 100, true))
        .thenThrow(new IllegalStateException("temporary error"));
    when(remediation.remediate(13L, Provider.SOFASCORE, 100, true)).thenReturn(result(0));
    var results = service.executeScheduledBatch(List.of(12L, 13L), 100, true);
    assertThat(results).extracting("status").containsExactly("FAILED", "COMPLETED");
    verify(snapshots).capture(1L, 12L, Provider.SOFASCORE);
    verify(snapshots).capture(1L, 13L, Provider.SOFASCORE);
  }

  private SeasonAnalyticsDataQualityRemediationApplicationService.RemediationResult result(
      int statisticsFailed) {
    return new SeasonAnalyticsDataQualityRemediationApplicationService.RemediationResult(
        12L,
        Provider.SOFASCORE,
        true,
        NOW,
        0,
        1,
        0,
        statisticsFailed,
        0,
        0,
        1,
        1,
        1,
        0,
        0,
        0,
        List.of(),
        List.of());
  }
}
