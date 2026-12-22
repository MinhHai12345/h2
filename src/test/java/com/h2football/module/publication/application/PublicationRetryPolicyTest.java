package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class PublicationRetryPolicyTest {
  private static final Instant NOW = Instant.parse("2026-12-22T08:00:00Z");

  @Test
  void appliesExponentialBackoffToDefinitiveRateLimitFailure() {
    PublicationRetryPolicy policy = new PublicationRetryPolicy(4, 30, 600);
    PublicationDeliveryResult result =
        new PublicationDeliveryResult(
            PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE,
            null,
            429,
            "FACEBOOK_HTTP_429",
            "Rate limit");

    PublicationRetryPolicy.Decision decision = policy.evaluate(2, result, NOW);

    assertThat(decision.retryAllowed()).isTrue();
    assertThat(decision.retryAt()).isEqualTo(NOW.plusSeconds(60));
  }

  @Test
  void respectsProviderRetryAfterWithoutExceedingConfiguredMaximum() {
    PublicationRetryPolicy policy = new PublicationRetryPolicy(4, 30, 600);
    PublicationDeliveryResult result =
        new PublicationDeliveryResult(
            PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE,
            null,
            429,
            "TELEGRAM_429",
            "Rate limit",
            120L);

    PublicationRetryPolicy.Decision decision = policy.evaluate(1, result, NOW);

    assertThat(decision.retryAllowed()).isTrue();
    assertThat(decision.retryAt()).isEqualTo(NOW.plusSeconds(120));
  }

  @Test
  void capsProviderRetryAfterAndExponentialBackoff() {
    PublicationRetryPolicy policy = new PublicationRetryPolicy(4, 30, 90);
    PublicationDeliveryResult result =
        new PublicationDeliveryResult(
            PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE,
            null,
            429,
            "TELEGRAM_429",
            "Rate limit",
            9000L);

    assertThat(policy.evaluate(3, result, NOW).retryAt()).isEqualTo(NOW.plusSeconds(90));
  }

  @Test
  void neverRetriesUnknownUnsupportedOrPermanentClientFailure() {
    PublicationRetryPolicy policy = new PublicationRetryPolicy(4, 30, 600);
    PublicationDeliveryResult unknown =
        new PublicationDeliveryResult(
            PublicationDeliveryResult.Outcome.DELIVERY_UNKNOWN,
            null,
            null,
            "TRANSPORT_UNKNOWN",
            "No response");
    PublicationDeliveryResult unsupported =
        new PublicationDeliveryResult(
            PublicationDeliveryResult.Outcome.UNSUPPORTED,
            null,
            400,
            "UNSUPPORTED",
            "Capability is not available");
    PublicationDeliveryResult unauthorized =
        new PublicationDeliveryResult(
            PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE,
            null,
            401,
            "FACEBOOK_HTTP_401",
            "Unauthorized");

    assertThat(policy.evaluate(1, unknown, NOW).retryAllowed()).isFalse();
    assertThat(policy.evaluate(1, unsupported, NOW).retryAllowed()).isFalse();
    assertThat(policy.evaluate(1, unauthorized, NOW).retryAllowed()).isFalse();
  }

  @Test
  void stopsAtMaximumAttemptCountAndRejectsInvalidAttemptNumbers() {
    PublicationRetryPolicy policy = new PublicationRetryPolicy(3, 30, 600);
    PublicationDeliveryResult rateLimit =
        new PublicationDeliveryResult(
            PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE,
            null,
            429,
            "FACEBOOK_HTTP_429",
            "Rate limit");

    assertThat(policy.evaluate(3, rateLimit, NOW).retryAllowed()).isFalse();
    assertThatIllegalArgumentException()
        .isThrownBy(() -> policy.evaluate(0, rateLimit, NOW));
  }
}
