package com.h2football.module.content.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ContentGenerationCircuitBreaker {
  private final int failureThreshold;
  private final Duration openDuration;
  private final Clock clock;
  private final AtomicInteger failures = new AtomicInteger();
  private final AtomicReference<Instant> openUntil = new AtomicReference<>();

  public ContentGenerationCircuitBreaker(
      @Value("${app.content.llm.circuit-breaker.failure-threshold:5}") int failureThreshold,
      @Value("${app.content.llm.circuit-breaker.open-duration-millis:30000}") long openMillis) {
    this(failureThreshold, Duration.ofMillis(openMillis), Clock.systemUTC());
  }

  ContentGenerationCircuitBreaker(int failureThreshold, Duration openDuration, Clock clock) {
    if (failureThreshold < 1
        || openDuration == null
        || openDuration.isNegative()
        || openDuration.isZero())
      throw new IllegalArgumentException("Circuit breaker limits are invalid");
    this.failureThreshold = failureThreshold;
    this.openDuration = openDuration;
    this.clock = clock;
  }

  public boolean allowRequest() {
    Instant until = openUntil.get();
    if (until == null) return true;
    if (clock.instant().isBefore(until)) return false;
    openUntil.compareAndSet(until, null);
    failures.set(0);
    return true;
  }

  public void recordSuccess() {
    failures.set(0);
    openUntil.set(null);
  }

  public void recordFailure() {
    if (failures.incrementAndGet() >= failureThreshold) {
      openUntil.set(clock.instant().plus(openDuration));
    }
  }

  public boolean isOpen() {
    Instant until = openUntil.get();
    return until != null && clock.instant().isBefore(until);
  }
}
