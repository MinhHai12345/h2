package com.h2football.module.publication.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.model.ContentDraft;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class PublicationLifecycleTest {
  private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");

  @Test
  void keepsScheduledPublicationUnsentUntilItIsClaimed() {
    ContentDraft draft = mock(ContentDraft.class);
    when(draft.getId()).thenReturn(14L);
    Instant scheduledAt = NOW.plusSeconds(3600);
    Publication publication = new Publication(draft, "@h2_channel", scheduledAt);

    assertThat(publication.getStatus()).isEqualTo(PublicationStatus.SCHEDULED);
    assertThat(publication.getScheduledAt()).isEqualTo(scheduledAt);
    assertThat(publication.getAttemptCount()).isZero();

    publication.beginAttempt();
    assertThat(publication.getStatus()).isEqualTo(PublicationStatus.SENDING);
    assertThat(publication.getAttemptCount()).isEqualTo(1);
  }

  @Test
  void cancelsOnlyUnstartedScheduledPublications() {
    ContentDraft draft = mock(ContentDraft.class);
    when(draft.getId()).thenReturn(15L);
    Publication publication = new Publication(draft, "@h2_channel", NOW.plusSeconds(60));

    publication.cancelSchedule();

    assertThat(publication.getStatus()).isEqualTo(PublicationStatus.CANCELLED);
    assertThat(publication.getLastErrorCode()).isEqualTo("SCHEDULE_CANCELLED");
    assertThatThrownBy(publication::cancelSchedule).isInstanceOf(IllegalStateException.class);

    Instant nextScheduledAt = NOW.plusSeconds(120);
    publication.reschedule(nextScheduledAt);
    assertThat(publication.getStatus()).isEqualTo(PublicationStatus.SCHEDULED);
    assertThat(publication.getScheduledAt()).isEqualTo(nextScheduledAt);
  }

  @Test
  void preventsAnotherSendUntilUnknownDeliveryIsReconciled() {
    ContentDraft draft = mock(ContentDraft.class);
    when(draft.getId()).thenReturn(12L);
    Publication publication = new Publication(draft, "@h2_channel");
    publication.beginAttempt();
    publication.complete(PublicationStatus.DELIVERY_UNKNOWN, null, "TRANSPORT_OUTCOME_UNKNOWN", NOW);

    assertThat(publication.getStatus()).isEqualTo(PublicationStatus.DELIVERY_UNKNOWN);
    assertThatThrownBy(publication::beginAttempt).isInstanceOf(IllegalStateException.class);

    publication.reconcileNotDelivered("operator", "Đã kiểm tra channel, không có message", NOW);
    assertThat(publication.getStatus()).isEqualTo(PublicationStatus.FAILED);
    assertThat(publication.getReconciledBy()).isEqualTo("operator");
    assertThat(publication.beginAttempt()).isEqualTo(2);
  }

  @Test
  void recordsPublishedMessageOnlyWithTelegramMessageId() {
    ContentDraft draft = mock(ContentDraft.class);
    when(draft.getId()).thenReturn(13L);
    Publication publication = new Publication(draft, "@h2_channel");
    publication.beginAttempt();

    assertThatThrownBy(() ->
        publication.complete(PublicationStatus.PUBLISHED, null, null, NOW))
        .isInstanceOf(IllegalArgumentException.class);

    publication.complete(PublicationStatus.PUBLISHED, 987L, null, NOW);
    assertThat(publication.getStatus()).isEqualTo(PublicationStatus.PUBLISHED);
    assertThat(publication.getTelegramMessageId()).isEqualTo(987L);
    assertThat(publication.getPublishedAt()).isEqualTo(NOW);
  }
}
