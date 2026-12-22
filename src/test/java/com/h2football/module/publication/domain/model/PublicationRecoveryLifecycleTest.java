package com.h2football.module.publication.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.model.ContentDraft;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class PublicationRecoveryLifecycleTest {
  private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");

  @Test
  void manualRequeueStartsFreshRetryBudgetWithoutReusingAttemptNumbers() {
    ContentDraft draft = mock(ContentDraft.class);
    when(draft.getId()).thenReturn(42L);
    Publication publication = new Publication(draft, "FACEBOOK:123");

    assertThat(publication.beginAttempt("FACEBOOK")).isEqualTo(1);
    publication.completeExternal(
        PublicationStatus.FAILED, "FACEBOOK", null, "HTTP_429", NOW);
    publication.moveToDeadLetter("Retry limit reached", NOW.plusSeconds(1));

    publication.requeueFromDeadLetter(NOW.plusSeconds(2));

    assertThat(publication.getStatus()).isEqualTo(PublicationStatus.PENDING);
    assertThat(publication.getAttemptCount()).isEqualTo(1);
    assertThat(publication.getRetryCycleAttemptCount()).isZero();

    assertThat(publication.beginAttempt("FACEBOOK")).isEqualTo(2);
    assertThat(publication.getAttemptCount()).isEqualTo(2);
    assertThat(publication.getRetryCycleAttemptCount()).isEqualTo(1);
  }
}
