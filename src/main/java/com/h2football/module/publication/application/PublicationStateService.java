package com.h2football.module.publication.application;

import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationAttempt;
import com.h2football.module.publication.domain.model.PublicationAttemptStatus;
import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationAttemptRepository;
import com.h2football.module.publication.domain.repository.PublicationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicationStateService {
  private final PublicationRepository publications;
  private final PublicationAttemptRepository attempts;
  private final Clock clock;

  public PublicationStateService(
      PublicationRepository publications,
      PublicationAttemptRepository attempts,
      Clock clock) {
    this.publications = publications;
    this.attempts = attempts;
    this.clock = clock;
  }

  @Transactional
  public Publication schedule(ContentDraft draft, String channelId, Instant scheduledAt) {
    if (scheduledAt == null || !scheduledAt.isAfter(Instant.now(clock))) {
      throw new IllegalArgumentException("scheduledAt must be in the future");
    }
    Publication publication = publications.findForUpdate(draft.getId(), channelId)
        .orElse(null);
    if (publication != null) {
      if (publication.getStatus() == PublicationStatus.SCHEDULED
          && scheduledAt.equals(publication.getScheduledAt())) {
        return publication;
      }
      if (publication.getStatus() == PublicationStatus.CANCELLED) {
        publication.reschedule(scheduledAt);
        return publications.save(publication);
      }
      throw new IllegalStateException("A publication already exists for this draft and channel");
    }
    return publications.saveAndFlush(new Publication(draft, channelId, scheduledAt));
  }

  @Transactional(readOnly = true)
  public List<Publication> findDueScheduled(Instant at, int limit) {
    return publications.findAllByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(
        PublicationStatus.SCHEDULED, at, PageRequest.of(0, limit));
  }

  @Transactional
  public Publication cancelSchedule(Long publicationId) {
    Publication publication = lockPublication(publicationId);
    publication.cancelSchedule();
    return publications.save(publication);
  }

  @Transactional
  public BeginAttemptResult beginAttempt(ContentDraft draft, String channelId) {
    Publication publication = publications.findForUpdate(draft.getId(), channelId)
        .orElseGet(() -> publications.saveAndFlush(new Publication(draft, channelId)));

    if (publication.getStatus() == PublicationStatus.SCHEDULED
        && publication.getScheduledAt() != null
        && publication.getScheduledAt().isAfter(Instant.now(clock))) {
      throw new IllegalStateException("Scheduled publication is not due yet");
    }
    if (publication.getStatus() == PublicationStatus.PUBLISHED) {
      return new BeginAttemptResult(publication.getId(), 0, false);
    }
    if (publication.getStatus() == PublicationStatus.DELIVERY_UNKNOWN
        || publication.getStatus() == PublicationStatus.SENDING) {
      throw new IllegalStateException(
          "Publication delivery must be reconciled before another send");
    }

    int attemptNumber = publication.beginAttempt();
    publications.saveAndFlush(publication);
    attempts.saveAndFlush(
        new PublicationAttempt(publication, attemptNumber, Instant.now(clock)));
    return new BeginAttemptResult(publication.getId(), attemptNumber, true);
  }

  @Transactional
  public Publication completeAttempt(
      Long publicationId, int attemptNumber, TelegramPublishResult result) {
    Publication publication = lockPublication(publicationId);
    if (publication.getStatus() != PublicationStatus.SENDING
        || publication.getAttemptCount() != attemptNumber) {
      throw new IllegalStateException("Publication attempt is no longer active");
    }

    Instant completedAt = Instant.now(clock);
    PublicationStatus status = result.delivered()
        ? PublicationStatus.PUBLISHED
        : result.definitiveFailure() ? PublicationStatus.FAILED : PublicationStatus.DELIVERY_UNKNOWN;
    publication.complete(status, result.messageId(), result.errorCode(), completedAt);

    PublicationAttempt attempt = findAttempt(publicationId, attemptNumber);
    if (status == PublicationStatus.DELIVERY_UNKNOWN) {
      attempt.markDeliveryUnknown(
          completedAt, result.httpStatus(), result.errorCode(), result.responseSummary());
    } else {
      attempt.complete(
          toAttemptStatus(status), completedAt, result.httpStatus(), result.messageId(),
          result.errorCode(), result.responseSummary());
    }
    attempts.save(attempt);
    return publications.save(publication);
  }

  @Transactional
  public Publication reconcilePublished(
      Long publicationId, Long messageId, String operator, String note) {
    Publication publication = lockPublication(publicationId);
    publication.reconcilePublished(messageId, operator, note, Instant.now(clock));
    completeReconciledAttempt(publication, PublicationAttemptStatus.PUBLISHED, messageId, null, note);
    return publications.save(publication);
  }

  @Transactional
  public Publication reconcileNotDelivered(Long publicationId, String operator, String reason) {
    Publication publication = lockPublication(publicationId);
    publication.reconcileNotDelivered(operator, reason, Instant.now(clock));
    completeReconciledAttempt(
        publication, PublicationAttemptStatus.FAILED, null,
        "MANUALLY_CONFIRMED_NOT_DELIVERED", reason);
    return publications.save(publication);
  }

  @Transactional(readOnly = true)
  public Publication get(Long publicationId) {
    return publications.findById(publicationId)
        .orElseThrow(() -> new PublicationNotFoundException(publicationId));
  }

  @Transactional(readOnly = true)
  public List<PublicationAttempt> getAttempts(Long publicationId) {
    get(publicationId);
    return attempts.findAllByPublicationIdOrderByAttemptNumberAsc(publicationId);
  }

  private Publication lockPublication(Long publicationId) {
    return publications.findByIdForUpdate(publicationId)
        .orElseThrow(() -> new PublicationNotFoundException(publicationId));
  }

  private PublicationAttempt findAttempt(Long publicationId, int attemptNumber) {
    return attempts.findByPublicationIdAndAttemptNumber(publicationId, attemptNumber)
        .orElseThrow(() -> new IllegalStateException("Publication attempt record is missing"));
  }

  private void completeReconciledAttempt(
      Publication publication,
      PublicationAttemptStatus status,
      Long messageId,
      String errorCode,
      String note) {
    PublicationAttempt attempt = findAttempt(publication.getId(), publication.getAttemptCount());
    if (attempt.getStatus() == PublicationAttemptStatus.STARTED
        || attempt.getStatus() == PublicationAttemptStatus.DELIVERY_UNKNOWN) {
      attempt.complete(
          status, Instant.now(clock), null, messageId, errorCode,
          "Manually reconciled: " + note);
      attempts.save(attempt);
    }
  }

  private PublicationAttemptStatus toAttemptStatus(PublicationStatus status) {
    return switch (status) {
      case PUBLISHED -> PublicationAttemptStatus.PUBLISHED;
      case FAILED -> PublicationAttemptStatus.FAILED;
      case DELIVERY_UNKNOWN -> PublicationAttemptStatus.DELIVERY_UNKNOWN;
      default -> throw new IllegalArgumentException("Unexpected publication status");
    };
  }

  public record BeginAttemptResult(Long publicationId, int attemptNumber, boolean shouldSend) {}
}
