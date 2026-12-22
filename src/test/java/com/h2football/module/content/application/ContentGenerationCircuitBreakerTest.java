package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class ContentGenerationCircuitBreakerTest {
  @Test
  void opensAfterThresholdAndAllowsRequestsAfterCooldown() {
    Clock clock = Clock.fixed(Instant.parse("2026-12-22T00:00:00Z"), ZoneOffset.UTC);
    var breaker = new ContentGenerationCircuitBreaker(2, Duration.ofSeconds(30), clock);
    breaker.recordFailure();
    assertThat(breaker.allowRequest()).isTrue();
    breaker.recordFailure();
    assertThat(breaker.isOpen()).isTrue();
    assertThat(breaker.allowRequest()).isFalse();
  }

  @Test
  void resetsAfterSuccessfulGeneration() {
    var breaker = new ContentGenerationCircuitBreaker(1, Duration.ofSeconds(30), Clock.systemUTC());
    breaker.recordFailure();
    breaker.recordSuccess();
    assertThat(breaker.allowRequest()).isTrue();
    assertThat(breaker.isOpen()).isFalse();
  }
}
