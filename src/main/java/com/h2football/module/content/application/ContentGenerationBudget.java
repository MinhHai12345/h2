package com.h2football.module.content.application;

import com.h2football.module.content.domain.repository.ContentGenerationRunRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.Semaphore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ContentGenerationBudget {
  private final ContentGenerationRunRepository runs;
  private final long dailyTokenLimit;
  private final Semaphore permits;
  private final Clock clock;

  public ContentGenerationBudget(
      ContentGenerationRunRepository runs,
      @Value("${app.content.llm.daily-token-budget:100000}") long dailyTokenLimit,
      @Value("${app.content.llm.max-concurrent-requests:2}") int maxConcurrent) {
    this(runs, dailyTokenLimit, maxConcurrent, Clock.systemUTC());
  }

  ContentGenerationBudget(
      ContentGenerationRunRepository runs, long dailyTokenLimit, int maxConcurrent, Clock clock) {
    if (dailyTokenLimit < 1 || maxConcurrent < 1) {
      throw new IllegalArgumentException("LLM budget and concurrency limits must be positive");
    }
    this.runs = runs;
    this.dailyTokenLimit = dailyTokenLimit;
    this.permits = new Semaphore(maxConcurrent);
    this.clock = clock;
  }

  public Permit acquire(int requestedTokenCeiling) {
    if (requestedTokenCeiling < 1) return null;
    long used =
        runs.sumSuccessfulTokensSince(
            LocalDate.now(clock.withZone(ZoneOffset.UTC)).atStartOfDay(ZoneOffset.UTC).toInstant());
    if (used + requestedTokenCeiling > dailyTokenLimit || !permits.tryAcquire()) return null;
    return new Permit(permits);
  }

  public static final class Permit implements AutoCloseable {
    private final Semaphore semaphore;
    private boolean closed;

    private Permit(Semaphore semaphore) {
      this.semaphore = semaphore;
    }

    @Override
    public void close() {
      if (!closed) {
        closed = true;
        semaphore.release();
      }
    }
  }
}
