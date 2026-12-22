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
    if (completedAttempts < 1 || result == null || now == null) {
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

    long multiplier = 1L << Math.min(20, completedAttempts - 1);
    Duration backoff;
    try {
      backoff = initialDelay.multipliedBy(multiplier);
    } catch (ArithmeticException exception) {
      backoff = maximumDelay;
    }

    Duration providerDelay =
        result.retryAfterSeconds() == null
            ? Duration.ZERO
            : Duration.ofSeconds(
                Math.min(result.retryAfterSeconds(), maximumDelay.getSeconds()));
    Duration delay = backoff.compareTo(providerDelay) >= 0 ? backoff : providerDelay;
    if (delay.compareTo(maximumDelay) > 0) {
      delay = maximumDelay;
    }
    return new Decision(
        true,
        now.plus(delay),
        result.retryAfterSeconds() == null
            ? "Definitive HTTP 408/429 response; bounded exponential backoff applies"
            : "Provider retry-after hint is respected within the configured maximum delay");
  }

  public boolean isRetryLimitReached(int completedAttempts, PublicationDeliveryResult result) {
    return result != null
        && result.outcome() == PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE
        && result.httpStatus() != null
        && (result.httpStatus() == 408 || result.httpStatus() == 429)
        && completedAttempts >= maximumAttempts;
  }

  public record Decision(boolean retryAllowed, Instant retryAt, String reason) {}
}
