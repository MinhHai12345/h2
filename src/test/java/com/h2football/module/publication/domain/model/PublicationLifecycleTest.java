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
