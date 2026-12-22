package com.h2football.module.publication.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.model.ContentDraft;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class PublicationAttemptLifecycleTest {
  private static final Instant REQUESTED_AT = Instant.parse("2026-12-07T09:59:00Z");
  private static final Instant COMPLETED_AT = Instant.parse("2026-12-07T10:00:00Z");

  @Test
  void allowsManualReconciliationAfterUnknownDelivery() {
    ContentDraft draft = mock(ContentDraft.class);
    when(draft.getId()).thenReturn(15L);
    Publication publication = new Publication(draft, "@h2_channel");
    publication.beginAttempt();
    PublicationAttempt attempt = new PublicationAttempt(publication, 1, REQUESTED_AT);
    attempt.markDeliveryUnknown(COMPLETED_AT, null, "TRANSPORT_OUTCOME_UNKNOWN", "No response");

    attempt.complete(
        PublicationAttemptStatus.PUBLISHED,
        COMPLETED_AT,
        null,
        1234L,
        null,
        "Manually reconciled: message exists");

    assertThat(attempt.getStatus()).isEqualTo(PublicationAttemptStatus.PUBLISHED);
    assertThat(attempt.getTelegramMessageId()).isEqualTo(1234L);
    assertThat(attempt.getResponseSummary()).contains("Manually reconciled");
    assertThatThrownBy(
            () ->
                attempt.complete(
                    PublicationAttemptStatus.FAILED, COMPLETED_AT, null, null, "ERROR", "retry"))
        .isInstanceOf(IllegalStateException.class);
  }
}
