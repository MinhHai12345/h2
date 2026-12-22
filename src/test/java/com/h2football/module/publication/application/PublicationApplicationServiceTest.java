package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.content.application.ContentDraftReadinessService;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import com.h2football.module.content.domain.repository.ContentDraftRepository;
import com.h2football.module.publication.application.PublicationStateService.BeginAttemptResult;
import com.h2football.module.publication.domain.model.Publication;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PublicationApplicationServiceTest {
  @Mock private ContentDraftRepository drafts;
  @Mock private ContentDraftReadinessService readiness;
  @Mock private PublicationStateService state;
  @Mock private TelegramPublisher telegram;

  private PublicationApplicationService service;
  private ContentDraft draft;
  private Publication publication;

  @BeforeEach
  void setUp() {
    service = new PublicationApplicationService(drafts, readiness, state, telegram, "@h2_channel");
    draft = org.mockito.Mockito.mock(ContentDraft.class);
    publication = org.mockito.Mockito.mock(Publication.class);
    lenient().when(draft.getStatus()).thenReturn(ContentDraftStatus.APPROVED);
    lenient().when(draft.getTitle()).thenReturn("Home vs Away");
    lenient().when(draft.getBody()).thenReturn("Preview body");
    when(drafts.findById(25L)).thenReturn(Optional.of(draft));
    lenient()
        .when(readiness.evaluate(draft))
        .thenReturn(new ContentDraftReadinessService.ReadinessResult(true, List.of(), List.of()));
    lenient().when(state.get(700L)).thenReturn(publication);
  }

  @Test
  void schedulesOnlyApprovedReadyDrafts() {
    Instant scheduledAt = Instant.now().plusSeconds(600);
    when(state.schedule(draft, "@h2_channel", scheduledAt)).thenReturn(publication);

    assertThat(service.schedule(25L, scheduledAt)).isSameAs(publication);

    verify(state).schedule(draft, "@h2_channel", scheduledAt);
    verify(telegram, never()).publish(any());
  }

  @Test
  void rejectsUnapprovedDraftBeforeScheduling() {
    when(draft.getStatus()).thenReturn(ContentDraftStatus.NEEDS_REVIEW);

    assertThatThrownBy(() -> service.schedule(25L, Instant.now().plusSeconds(600)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Only approved drafts");
    verify(state, never()).schedule(any(), any(), any());
  }

  @Test
  void publishesApprovedReadyDraftAndPersistsFinalState() {
    when(state.beginAttempt(draft, "@h2_channel"))
        .thenReturn(new BeginAttemptResult(700L, 1, true));
    when(telegram.publish("Home vs Away\n\nPreview body"))
        .thenReturn(new TelegramPublishResult(true, false, 901L, 200, null, "Telegram accepted"));

    Publication result = service.publish(25L);

    assertThat(result).isSameAs(publication);
    verify(state)
        .completeAttempt(
            org.mockito.ArgumentMatchers.eq(700L),
            org.mockito.ArgumentMatchers.eq(1),
            org.mockito.ArgumentMatchers.argThat(TelegramPublishResult::delivered));
  }

  @Test
  void recordsUnknownOutcomeWhenTransportThrowsAndDoesNotRetryAutomatically() {
    when(state.beginAttempt(draft, "@h2_channel"))
        .thenReturn(new BeginAttemptResult(700L, 1, true));
    when(telegram.publish(any())).thenThrow(new RuntimeException("connection timeout"));

    service.publish(25L);

    verify(state)
        .completeAttempt(
            org.mockito.ArgumentMatchers.eq(700L),
            org.mockito.ArgumentMatchers.eq(1),
            org.mockito.ArgumentMatchers.argThat(
                result ->
                    !result.delivered()
                        && !result.definitiveFailure()
                        && "TRANSPORT_OUTCOME_UNKNOWN".equals(result.errorCode())));

    when(state.beginAttempt(draft, "@h2_channel"))
        .thenThrow(new IllegalStateException("Publication delivery must be reconciled"));
    assertThatThrownBy(() -> service.publish(25L)).isInstanceOf(IllegalStateException.class);
    verify(telegram).publish(any());
  }

  @Test
  void blocksDraftWhenReadinessFails() {
    when(readiness.evaluate(draft))
        .thenReturn(
            new ContentDraftReadinessService.ReadinessResult(
                false, List.of("DRAFT_NOT_APPROVED"), List.of()));

    assertThatThrownBy(() -> service.publish(25L)).isInstanceOf(IllegalStateException.class);
    verify(state, never()).beginAttempt(any(), any());
    verify(telegram, never()).publish(any());
  }

  @Test
  void returnsExistingPublishedPublicationWithoutSendingAgain() {
    when(state.beginAttempt(draft, "@h2_channel"))
        .thenReturn(new BeginAttemptResult(700L, 0, false));

    service.publish(25L);

    verify(state, never()).completeAttempt(any(), anyInt(), any());
    verify(telegram, never()).publish(any());
  }
}
