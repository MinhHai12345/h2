package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationAttempt;
import com.h2football.module.publication.domain.model.PublicationAttemptStatus;
import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationAttemptRepository;
import com.h2football.module.publication.domain.repository.PublicationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PublicationStateServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");

  @Mock private PublicationRepository publications;
  @Mock private PublicationAttemptRepository attempts;
  @Mock private PublicationAuditService audit;

  private PublicationStateService service;
  private ContentDraft draft;
  private Publication publication;

  @BeforeEach
  void setUp() {
    service =
        new PublicationStateService(publications, attempts, Clock.fixed(NOW, ZoneOffset.UTC), audit);
    draft = org.mockito.Mockito.mock(ContentDraft.class);
    lenient().when(draft.getId()).thenReturn(44L);
    publication = new Publication(draft, "@h2_channel");
    ReflectionTestUtils.setField(publication, "id", 88L);
    lenient()
        .when(publications.saveAndFlush(any(Publication.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    lenient()
        .when(publications.save(any(Publication.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    lenient()
        .when(attempts.saveAndFlush(any(PublicationAttempt.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
  }

  @Test
  void persistsScheduleAndReturnsSameScheduleForIdempotentRequest() {
    Instant scheduledAt = NOW.plusSeconds(1800);
    when(publications.findForUpdate(44L, "@h2_channel")).thenReturn(Optional.empty());

    Publication scheduled = service.schedule(draft, "@h2_channel", scheduledAt);
    when(publications.findForUpdate(44L, "@h2_channel")).thenReturn(Optional.of(scheduled));

    Publication repeated = service.schedule(draft, "@h2_channel", scheduledAt);

    assertThat(scheduled.getStatus()).isEqualTo(PublicationStatus.SCHEDULED);
    assertThat(scheduled.getScheduledAt()).isEqualTo(scheduledAt);
    assertThat(repeated).isSameAs(scheduled);
    verify(publications).saveAndFlush(any(Publication.class));
  }

  @Test
  void rejectsScheduleThatIsNotInTheFuture() {
    assertThatThrownBy(() -> service.schedule(draft, "@h2_channel", NOW))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void commitsSendingStateAndStartedAttemptBeforeReturningToPublisher() {
    when(publications.findForUpdate(44L, "@h2_channel")).thenReturn(Optional.of(publication));

    PublicationStateService.BeginAttemptResult result =
        service.beginAttempt(draft, "@h2_channel", PublicationPlatform.FACEBOOK);

    assertThat(result.shouldSend()).isTrue();
    assertThat(result.publicationId()).isEqualTo(88L);
    assertThat(result.attemptNumber()).isEqualTo(1);
    assertThat(publication.getStatus()).isEqualTo(PublicationStatus.SENDING);
    assertThat(publication.getProviderPlatform()).isEqualTo("FACEBOOK");

    ArgumentCaptor<PublicationAttempt> captor = ArgumentCaptor.forClass(PublicationAttempt.class);
    verify(attempts).saveAndFlush(captor.capture());
    assertThat(captor.getValue().getStatus()).isEqualTo(PublicationAttemptStatus.STARTED);
  }

  @Test
  void recordsAuditEventWhenAnAttemptStarts() {
    when(publications.findForUpdate(44L, "@h2_channel"))
        .thenReturn(Optional.of(publication));

    service.beginAttempt(draft, "@h2_channel", PublicationPlatform.FACEBOOK);

    verify(audit)
        .record(
            publication,
            "ATTEMPT_STARTED",
            "PENDING",
            "SENDING",
            "SYSTEM",
            "Provider dispatch started");
  }

  @Test
  void refusesConcurrentSendWhileAnAttemptIsInProgress() {
    publication.beginAttempt();
    when(publications.findForUpdate(44L, "@h2_channel")).thenReturn(Optional.of(publication));

    assertThatThrownBy(() -> service.beginAttempt(draft, "@h2_channel"))
        .isInstanceOf(IllegalStateException.class);
    verify(attempts, never()).saveAndFlush(any(PublicationAttempt.class));
  }

  @Test
  void recordsUnknownDeliveryOnTheDurableAttempt() {
    publication.beginAttempt();
    PublicationAttempt attempt = new PublicationAttempt(publication, 1, NOW.minusSeconds(10));
    when(publications.findByIdForUpdate(88L)).thenReturn(Optional.of(publication));
    when(attempts.findByPublicationIdAndAttemptNumber(88L, 1)).thenReturn(Optional.of(attempt));

    service.completeAttempt(
        88L,
        1,
        new TelegramPublishResult(
            false, false, null, null, "TRANSPORT_OUTCOME_UNKNOWN", "No response"));

    assertThat(publication.getStatus()).isEqualTo(PublicationStatus.DELIVERY_UNKNOWN);
    assertThat(attempt.getStatus()).isEqualTo(PublicationAttemptStatus.DELIVERY_UNKNOWN);
    assertThat(attempt.getCompletedAt()).isEqualTo(NOW);
  }

  @Test
  void schedulesOnlyFutureRetryAfterDefinitiveFailure() {
    publication.beginAttempt("FACEBOOK");
    publication.completeExternal(PublicationStatus.FAILED, "FACEBOOK", null, "FACEBOOK_429", NOW);
    when(publications.findByIdForUpdate(88L)).thenReturn(Optional.of(publication));

    service.scheduleRetry(88L, 1, NOW.plusSeconds(90));

    assertThat(publication.getStatus()).isEqualTo(PublicationStatus.RETRY_WAIT);
    assertThat(publication.getNextRetryAt()).isEqualTo(NOW.plusSeconds(90));
    assertThatThrownBy(() -> service.scheduleRetry(88L, 1, NOW))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void reconciliationUpdatesTheExistingAttemptAndAllowsExplicitRetry() {
    publication.beginAttempt();
    PublicationAttempt attempt = new PublicationAttempt(publication, 1, NOW.minusSeconds(10));
    attempt.markDeliveryUnknown(
        NOW.minusSeconds(5), null, "TRANSPORT_OUTCOME_UNKNOWN", "No response");
    when(publications.findByIdForUpdate(88L)).thenReturn(Optional.of(publication));
    when(attempts.findByPublicationIdAndAttemptNumber(88L, 1)).thenReturn(Optional.of(attempt));

    service.reconcileNotDelivered(88L, "editor", "Đã xác nhận channel không có bài viết");

    assertThat(publication.getStatus()).isEqualTo(PublicationStatus.FAILED);
    assertThat(attempt.getStatus()).isEqualTo(PublicationAttemptStatus.FAILED);
    assertThat(attempt.getResponseSummary()).contains("Manually reconciled");
    assertThat(publication.beginAttempt()).isEqualTo(2);
  }
}
