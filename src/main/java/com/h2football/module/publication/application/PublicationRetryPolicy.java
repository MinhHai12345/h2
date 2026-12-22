package com.h2football.module.publication.application;

import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PublicationRetryPolicy {
  private final int maximumAttempts;
  private final Duration initialDelay;
  private final Duration maximumDelay;

  public PublicationRetryPolicy(
      @Value("${app.social.publication.retry.maximum-attempts:4}") int maximumAttempts,
      @Value("${app.social.publication.retry.initial-delay-seconds:30}") long initialDelaySeconds,
      @Value("${app.social.publication.retry.maximum-delay-seconds:1800}") long maximumDelaySeconds) {
    if (maximumAttempts < 1
        || maximumAttempts > 12
        || initialDelaySeconds < 1
        || maximumDelaySeconds < initialDelaySeconds) {
      throw new IllegalArgumentException("Invalid publication retry policy configuration");
    }
    this.maximumAttempts = maximumAttempts;
    this.initialDelay = Duration.ofSeconds(initialDelaySeconds);
    this.maximumDelay = Duration.ofSeconds(maximumDelaySeconds);
  }

  public Decision evaluate(
      int completedAttempts, PublicationDeliveryResult result, Instant now) {
    if (completedAttempts < 0 || result == null || now == null) {
      throw new IllegalArgumentException("Retry evaluation input is incomplete");
    }
    boolean retryableStatus =
        result.httpStatus() != null
            && (result.httpStatus() == 408 || result.httpStatus() == 429);
    if (result.outcome() != PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE
        || !retryableStatus
        || completedAttempts >= maximumAttempts) {
      return new Decision(
          false,
          null,
          "Only definitive HTTP 408/429 responses are retryable and the attempt limit applies");
    }

    long multiplier = 1L << Math.min(20, Math.max(0, completedAttempts - 1));
    Duration delay;
    try {
      delay = initialDelay.multipliedBy(multiplier);
    } catch (ArithmeticException exception) {
      delay = maximumDelay;
    }
    if (delay.compareTo(maximumDelay) > 0) {
      delay = maximumDelay;
    }
    return new Decision(
        true, now.plus(delay), "Definitive rate-limit or timeout response; exponential backoff applies");
  }

  public record Decision(boolean retryAllowed, Instant retryAt, String reason) {}
}
