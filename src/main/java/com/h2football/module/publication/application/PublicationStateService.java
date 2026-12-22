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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicationStateService {
  private final PublicationRepository publications;
  private final PublicationAttemptRepository attempts;
  private final Clock clock;
  private final PublicationAuditService audit;

  @Autowired
  public PublicationStateService(
      PublicationRepository publications,
      PublicationAttemptRepository attempts,
      Clock clock,
      PublicationAuditService audit) {
    this.publications = publications;
    this.attempts = attempts;
    this.clock = clock;
    this.audit = audit;
  }

  public PublicationStateService(
      PublicationRepository publications, PublicationAttemptRepository attempts, Clock clock) {
    this(publications, attempts, clock, null);
  }

  private void recordAudit(
      Publication publication, String event, String previousStatus, String actor, String reason) {
    if (audit != null) {
      audit.record(
          publication, event, previousStatus, publication.getStatus().name(), actor, reason);
    }
  }

  @Transactional
  public Publication schedule(ContentDraft draft, String channelId, Instant scheduledAt) {
    if (scheduledAt == null || !scheduledAt.isAfter(Instant.now(clock))) {
      throw new IllegalArgumentException("scheduledAt must be in the future");
    }
    Publication publication = publications.findForUpdate(draft.getId(), channelId).orElse(null);
    if (publication != null) {
      if (publication.getStatus() == PublicationStatus.SCHEDULED
          && scheduledAt.equals(publication.getScheduledAt())) {
        return publication;
      }
      if (publication.getStatus() == PublicationStatus.CANCELLED) {
        publication.reschedule(scheduledAt);
        Publication saved = publications.save(publication);
        recordAudit(saved, "PUBLICATION_RESCHEDULED", "CANCELLED", "SYSTEM", "Schedule restored");
        return saved;
      }
      throw new IllegalStateException("A publication already exists for this draft and channel");
    }
    Publication created = publications.saveAndFlush(new Publication(draft, channelId, scheduledAt));
    recordAudit(created, "PUBLICATION_SCHEDULED", null, "SYSTEM", "Scheduled publication created");
    return created;
  }

  @Transactional(readOnly = true)
  public List<Publication> findDueScheduled(Instant at, int limit) {
    return publications.findAllByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(
        PublicationStatus.SCHEDULED, at, PageRequest.of(0, limit));
  }

  @Transactional(readOnly = true)
  public List<Publication> findDueRetries(Instant at, int limit) {
    return publications.findAllByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
        PublicationStatus.RETRY_WAIT, at, PageRequest.of(0, limit));
  }

  @Transactional
  public Publication scheduleRetry(Long publicationId, int attemptNumber, Instant retryAt) {
    if (retryAt == null || !retryAt.isAfter(Instant.now(clock))) {
      throw new IllegalArgumentException("retryAt must be in the future");
    }
    Publication publication = lockPublication(publicationId);
    if (publication.getAttemptCount() != attemptNumber
        || publication.getStatus() != PublicationStatus.FAILED) {
      throw new IllegalStateException(
          "Only the latest definitive failure can be scheduled for retry");
    }
    publication.scheduleRetry(retryAt);
    Publication saved = publications.save(publication);
    recordAudit(saved, "RETRY_SCHEDULED", "FAILED", "SYSTEM", "Retry scheduled");
    return saved;
  }

  @Transactional
  public Publication cancelSchedule(Long publicationId) {
    Publication publication = lockPublication(publicationId);
    String previousStatus = publication.getStatus().name();
    publication.cancelSchedule();
    Publication saved = publications.save(publication);
    recordAudit(
        saved, "SCHEDULE_CANCELLED", previousStatus, "SYSTEM", "Scheduled publication cancelled");
    return saved;
  }

  @Transactional
  public BeginAttemptResult beginAttempt(ContentDraft draft, String channelId) {
    return beginAttempt(draft, channelId, PublicationPlatform.TELEGRAM);
  }

  @Transactional
  public BeginAttemptResult beginAttempt(
      ContentDraft draft, String channelId, PublicationPlatform platform) {
    if (draft == null || channelId == null || channelId.isBlank() || platform == null) {
      throw new IllegalArgumentException("Draft, channel and provider platform are required");
    }
    Publication publication =
        publications
            .findForUpdate(draft.getId(), channelId)
            .orElseGet(() -> publications.saveAndFlush(new Publication(draft, channelId)));

    if (publication.getStatus() == PublicationStatus.SCHEDULED
        && (publication.getScheduledAt() == null
            || publication.getScheduledAt().isAfter(Instant.now(clock)))) {
      throw new IllegalStateException("Scheduled publication is not due yet");
    }
    if (publication.getStatus() == PublicationStatus.RETRY_WAIT
        && (publication.getNextRetryAt() == null
            || publication.getNextRetryAt().isAfter(Instant.now(clock)))) {
      throw new IllegalStateException("Publication retry is not due yet");
    }
    if (publication.getStatus() == PublicationStatus.PUBLISHED) {
      return new BeginAttemptResult(publication.getId(), 0, false);
    }
    if (publication.getStatus() == PublicationStatus.DELIVERY_UNKNOWN
        || publication.getStatus() == PublicationStatus.SENDING) {
      throw new IllegalStateException(
          "Publication delivery must be reconciled before another send");
    }

    String previousStatus = publication.getStatus().name();
    int attemptNumber = publication.beginAttempt(platform.name());
    publications.saveAndFlush(publication);
    attempts.saveAndFlush(new PublicationAttempt(publication, attemptNumber, Instant.now(clock)));
    recordAudit(
        publication, "ATTEMPT_STARTED", previousStatus, "SYSTEM", "Provider dispatch started");
    return new BeginAttemptResult(publication.getId(), attemptNumber, true);
  }

  @Transactional
  public Publication completeAttempt(
      Long publicationId, int attemptNumber, TelegramPublishResult result) {
    Publication publication = lockActiveAttempt(publicationId, attemptNumber);
    Instant completedAt = Instant.now(clock);
    PublicationStatus status =
        result.delivered()
            ? PublicationStatus.PUBLISHED
            : result.definitiveFailure()
                ? PublicationStatus.FAILED
                : PublicationStatus.DELIVERY_UNKNOWN;
    publication.complete(status, result.messageId(), result.errorCode(), completedAt);

    PublicationAttempt attempt = findAttempt(publicationId, attemptNumber);
    if (status == PublicationStatus.DELIVERY_UNKNOWN) {
      attempt.markDeliveryUnknown(
          completedAt,
          result.httpStatus(),
          "TELEGRAM",
          result.errorCode(),
          result.responseSummary());
    } else {
      attempt.complete(
          toAttemptStatus(status),
          completedAt,
          result.httpStatus(),
          result.messageId(),
          result.errorCode(),
          result.responseSummary());
    }
    attempts.save(attempt);
    Publication saved = publications.save(publication);
    recordAudit(saved, "ATTEMPT_COMPLETED", "SENDING", "SYSTEM", result.errorCode());
    return saved;
  }

  @Transactional
  public Publication completeExternalAttempt(
      Long publicationId,
      int attemptNumber,
      PublicationPlatform platform,
      PublicationDeliveryResult result) {
    Publication publication = lockActiveAttempt(publicationId, attemptNumber);
    Instant completedAt = Instant.now(clock);
    PublicationStatus status =
        switch (result.outcome()) {
          case DELIVERED -> PublicationStatus.PUBLISHED;
          case DEFINITIVE_FAILURE, UNSUPPORTED -> PublicationStatus.FAILED;
          case DELIVERY_UNKNOWN -> PublicationStatus.DELIVERY_UNKNOWN;
        };
    publication.completeExternal(
        status, platform.name(), result.externalPostId(), result.errorCode(), completedAt);

    PublicationAttempt attempt = findAttempt(publicationId, attemptNumber);
    if (status == PublicationStatus.DELIVERY_UNKNOWN) {
      attempt.markDeliveryUnknown(
          completedAt,
          result.httpStatus(),
          platform.name(),
          result.errorCode(),
          result.responseSummary());
    } else {
      attempt.completeExternal(
          toAttemptStatus(status),
          completedAt,
          result.httpStatus(),
          platform.name(),
          result.externalPostId(),
          result.errorCode(),
          result.responseSummary());
    }
    attempts.save(attempt);
    Publication saved = publications.save(publication);
    recordAudit(saved, "ATTEMPT_COMPLETED", "SENDING", "SYSTEM", result.errorCode());
    return saved;
  }

  @Transactional
  public Publication reconcilePublished(
      Long publicationId, Long messageId, String operator, String note) {
    Publication publication = lockPublication(publicationId);
    String previousStatus = publication.getStatus().name();
    publication.reconcilePublished(messageId, operator, note, Instant.now(clock));
    PublicationAttempt attempt = findAttempt(publicationId, publication.getAttemptCount());
    if (attempt.getStatus() == PublicationAttemptStatus.STARTED
        || attempt.getStatus() == PublicationAttemptStatus.DELIVERY_UNKNOWN) {
      attempt.completeExternal(
          PublicationAttemptStatus.PUBLISHED,
          Instant.now(clock),
          null,
          "TELEGRAM",
          String.valueOf(messageId),
          null,
          "Manually reconciled: " + note);
    }
    Publication saved = publications.save(publication);
    recordAudit(saved, "DELIVERY_RECONCILED_PUBLISHED", previousStatus, operator, note);
    return saved;
  }

  @Transactional
  public Publication reconcileExternalPublished(
      Long publicationId,
      PublicationPlatform platform,
      String externalPostId,
      String operator,
      String note) {
    Publication publication = lockPublication(publicationId);
    String previousStatus = publication.getStatus().name();
    Instant at = Instant.now(clock);
    publication.reconcileExternalPublished(platform.name(), externalPostId, operator, note, at);
    PublicationAttempt attempt = findAttempt(publicationId, publication.getAttemptCount());
    if (attempt.getStatus() == PublicationAttemptStatus.STARTED
        || attempt.getStatus() == PublicationAttemptStatus.DELIVERY_UNKNOWN) {
      attempt.completeExternal(
          PublicationAttemptStatus.PUBLISHED,
          at,
          null,
          platform.name(),
          externalPostId,
          null,
          "Manually reconciled: " + note);
    }
    Publication saved = publications.save(publication);
    recordAudit(saved, "DELIVERY_RECONCILED_PUBLISHED", previousStatus, operator, note);
    return saved;
  }

  @Transactional
  public Publication reconcileNotDelivered(Long publicationId, String operator, String reason) {
    Publication publication = lockPublication(publicationId);
    String previousStatus = publication.getStatus().name();
    publication.reconcileNotDelivered(operator, reason, Instant.now(clock));
    PublicationAttempt attempt = findAttempt(publicationId, publication.getAttemptCount());
    if (attempt.getStatus() == PublicationAttemptStatus.STARTED
        || attempt.getStatus() == PublicationAttemptStatus.DELIVERY_UNKNOWN) {
      attempt.completeExternal(
          PublicationAttemptStatus.FAILED,
          Instant.now(clock),
          null,
          publication.getProviderPlatform(),
          null,
          "MANUALLY_CONFIRMED_NOT_DELIVERED",
          "Manually reconciled: " + reason);
    }
    Publication saved = publications.save(publication);
    recordAudit(saved, "DELIVERY_RECONCILED_NOT_DELIVERED", previousStatus, operator, reason);
    return saved;
  }

  @Transactional(readOnly = true)
  public Publication get(Long publicationId) {
    return publications
        .findById(publicationId)
        .orElseThrow(() -> new PublicationNotFoundException(publicationId));
  }

  @Transactional(readOnly = true)
  public List<PublicationAttempt> getAttempts(Long publicationId) {
    get(publicationId);
    return attempts.findAllByPublicationIdOrderByAttemptNumberAsc(publicationId);
  }

  private Publication lockPublication(Long publicationId) {
    return publications
        .findByIdForUpdate(publicationId)
        .orElseThrow(() -> new PublicationNotFoundException(publicationId));
  }

  private Publication lockActiveAttempt(Long publicationId, int attemptNumber) {
    Publication publication = lockPublication(publicationId);
    if (publication.getStatus() != PublicationStatus.SENDING
        || publication.getAttemptCount() != attemptNumber) {
      throw new IllegalStateException("Publication attempt is no longer active");
    }
    return publication;
  }

  private PublicationAttempt findAttempt(Long publicationId, int attemptNumber) {
    return attempts
        .findByPublicationIdAndAttemptNumber(publicationId, attemptNumber)
        .orElseThrow(() -> new IllegalStateException("Publication attempt record is missing"));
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
