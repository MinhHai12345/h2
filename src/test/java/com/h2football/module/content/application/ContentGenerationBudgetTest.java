package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.repository.ContentGenerationRunRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class ContentGenerationBudgetTest {
  @Test
  void rejectsRequestsThatWouldExceedTheDailyTokenBudget() {
    ContentGenerationRunRepository runs = mock(ContentGenerationRunRepository.class);
    when(runs.sumSuccessfulTokensSince(any())).thenReturn(900L);
    var budget =
        new ContentGenerationBudget(
            runs, 1000, 2, Clock.fixed(Instant.parse("2026-12-22T12:00:00Z"), ZoneOffset.UTC));
    assertThat(budget.acquire(101)).isNull();
  }

  @Test
  void releasesConcurrencyPermitAfterRequestCompletes() {
    ContentGenerationRunRepository runs = mock(ContentGenerationRunRepository.class);
    when(runs.sumSuccessfulTokensSince(any())).thenReturn(0L);
    var budget = new ContentGenerationBudget(runs, 1000, 1, Clock.systemUTC());
    try (var permit = budget.acquire(100)) {
      assertThat(permit).isNotNull();
      assertThat(budget.acquire(100)).isNull();
    }
    assertThat(budget.acquire(100)).isNotNull();
  }
}
