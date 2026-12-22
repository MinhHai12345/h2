package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class PublicationDeliveryResultTest {
  @Test
  void requiresExternalIdentityForDeliveredOutcome() {
    assertThatIllegalArgumentException()
        .isThrownBy(
            () ->
                new PublicationDeliveryResult(
                    PublicationDeliveryResult.Outcome.DELIVERED,
                    null,
                    200,
                    null,
                    "accepted"))
        .withMessageContaining("external post id");
  }

  @Test
  void validatesAndBoundsProviderMetadata() {
    PublicationDeliveryResult result =
        new PublicationDeliveryResult(
            PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE,
            null,
            429,
            "E".repeat(100),
            "M".repeat(600),
            30L);

    assertThat(result.errorCode()).hasSize(80);
    assertThat(result.responseSummary()).hasSize(500);
    assertThat(result.retryAfterSeconds()).isEqualTo(30L);
    assertThatIllegalArgumentException()
        .isThrownBy(
            () ->
                new PublicationDeliveryResult(
                    PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE,
                    null,
                    700,
                    null,
                    "invalid status"));
    assertThatIllegalArgumentException()
        .isThrownBy(
            () ->
                new PublicationDeliveryResult(
                    PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE,
                    null,
                    429,
                    null,
                    "negative retry hint",
                    -1L));
  }
}
