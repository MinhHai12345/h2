package com.h2football.module.publication.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.content.domain.model.ContentDraft;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
    name = "publications",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_publication_draft_channel",
            columnNames = {"draft_id", "channel_id"}))
public class Publication extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "draft_id", nullable = false)
  private ContentDraft draft;

  @Column(name = "channel_id", nullable = false, length = 160)
  private String channelId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private PublicationStatus status;

  @Column(name = "scheduled_at")
  private Instant scheduledAt;

  @Column(name = "next_retry_at")
  private Instant nextRetryAt;

  @Column(name = "attempt_count", nullable = false)
  private int attemptCount;

  @Column(name = "retry_cycle_start_attempt", nullable = false)
  private int retryCycleStartAttempt;

  @Column(name = "telegram_message_id")
  private Long telegramMessageId;

  @Column(name = "provider_post_id", length = 255)
  private String providerPostId;

  @Column(name = "provider_platform", length = 32)
  private String providerPlatform;

  @Column(name = "published_at")
  private Instant publishedAt;

  @Column(name = "last_error_code", length = 80)
  private String lastErrorCode;

  @Column(name = "reconciled_by", length = 120)
  private String reconciledBy;

  @Column(name = "reconciled_at")
  private Instant reconciledAt;

  @Column(name = "reconciliation_note", length = 1000)
  private String reconciliationNote;

  @Column(name = "dead_lettered_at")
  private Instant deadLetteredAt;

  @Column(name = "dead_letter_reason", length = 500)
  private String deadLetterReason;

  protected Publication() {}

  public Publication(ContentDraft draft, String channelId) {
    this(draft, channelId, null);
  }

  public Publication(ContentDraft draft, String channelId, Instant scheduledAt) {
    if (draft == null || draft.getId() == null) {
      throw new IllegalArgumentException("A persisted content draft is required");
    }
    if (channelId == null || channelId.isBlank() || channelId.trim().length() > 160) {
      throw new IllegalArgumentException("A valid channelId is required");
    }
    this.draft = draft;
    this.channelId = channelId.trim();
    this.scheduledAt = scheduledAt;
    this.status = scheduledAt == null ? PublicationStatus.PENDING : PublicationStatus.SCHEDULED;
  }

  public int beginAttempt() {
    return beginAttempt("TELEGRAM");
  }

  public int beginAttempt(String platform) {
    if (status != PublicationStatus.PENDING
        && status != PublicationStatus.FAILED
        && status != PublicationStatus.SCHEDULED
        && status != PublicationStatus.RETRY_WAIT) {
      throw new IllegalStateException("Publication is not eligible for a new attempt");
    }
    if (platform == null || platform.isBlank()) {
      throw new IllegalArgumentException("Provider platform is required");
    }
    status = PublicationStatus.SENDING;
    providerPlatform = platform;
    nextRetryAt = null;
    return ++attemptCount;
  }

  public void scheduleRetry(Instant retryAt) {
    if (status != PublicationStatus.FAILED || retryAt == null) {
      throw new IllegalStateException("Only a definitive failed publication can enter retry wait");
    }
    status = PublicationStatus.RETRY_WAIT;
    nextRetryAt = retryAt;
  }

  public void complete(
      PublicationStatus resultStatus, Long messageId, String errorCode, Instant completedAt) {
    if (resultStatus == PublicationStatus.PUBLISHED && (messageId == null || messageId <= 0)) {
      throw new IllegalArgumentException("A valid Telegram message id is required");
    }
    completeExternal(
        resultStatus,
        "TELEGRAM",
        messageId == null ? null : messageId.toString(),
        errorCode,
        completedAt);
    telegramMessageId = messageId;
  }

  public void completeExternal(
      PublicationStatus resultStatus,
      String platform,
      String externalPostId,
      String errorCode,
      Instant completedAt) {
    if (status != PublicationStatus.SENDING) {
      throw new IllegalStateException("Publication is not currently sending");
    }
    if (completedAt == null || platform == null || platform.isBlank()) {
      throw new IllegalArgumentException("Completion timestamp and provider platform are required");
    }
    if (resultStatus != PublicationStatus.PUBLISHED
        && resultStatus != PublicationStatus.FAILED
        && resultStatus != PublicationStatus.DELIVERY_UNKNOWN) {
      throw new IllegalArgumentException("Invalid attempt result");
    }
    if (resultStatus == PublicationStatus.PUBLISHED
        && (externalPostId == null || externalPostId.isBlank())) {
      throw new IllegalArgumentException("A delivered publication requires an external post id");
    }
    if (externalPostId != null && externalPostId.length() > 255) {
      throw new IllegalArgumentException("External post id must not exceed 255 characters");
    }
    status = resultStatus;
    providerPlatform = platform;
    providerPostId = externalPostId;
    telegramMessageId = "TELEGRAM".equals(platform) ? parseTelegramId(externalPostId) : null;
    publishedAt = resultStatus == PublicationStatus.PUBLISHED ? completedAt : null;
    lastErrorCode = errorCode;
    nextRetryAt = null;
  }

  public void moveToDeadLetter(String reason, Instant at) {
    if (status != PublicationStatus.FAILED || reason == null || reason.isBlank() || at == null) {
      throw new IllegalStateException("Only a definitive failed publication can enter dead-letter");
    }
    status = PublicationStatus.DEAD_LETTER;
    deadLetterReason = reason.trim().substring(0, Math.min(500, reason.trim().length()));
    deadLetteredAt = at;
    nextRetryAt = null;
  }

  public void requeueFromDeadLetter(Instant at) {
    if (status != PublicationStatus.DEAD_LETTER || at == null) {
      throw new IllegalStateException("Only a dead-letter publication can be requeued");
    }
    status = PublicationStatus.PENDING;
    retryCycleStartAttempt = attemptCount;
    nextRetryAt = null;
    deadLetterReason = null;
    deadLetteredAt = null;
    lastErrorCode = null;
  }

  public Instant getDeadLetteredAt() {
    return deadLetteredAt;
  }

  public String getDeadLetterReason() {
    return deadLetterReason;
  }

  public void reschedule(Instant next) {
    if (status != PublicationStatus.CANCELLED || attemptCount != 0) {
      throw new IllegalStateException("Only a cancelled, unstarted publication can be rescheduled");
    }
    if (next == null) {
      throw new IllegalArgumentException("scheduledAt is required");
    }
    scheduledAt = next;
    status = PublicationStatus.SCHEDULED;
    lastErrorCode = null;
  }

  public void cancelSchedule() {
    if (status != PublicationStatus.SCHEDULED || attemptCount != 0) {
      throw new IllegalStateException("Only an unstarted scheduled publication can be cancelled");
    }
    status = PublicationStatus.CANCELLED;
    lastErrorCode = "SCHEDULE_CANCELLED";
  }

  public void reconcilePublished(Long messageId, String operator, String note, Instant at) {
    if (messageId == null || messageId <= 0) {
      throw new IllegalArgumentException("A valid Telegram message id is required");
    }
    reconcileExternalPublished("TELEGRAM", messageId.toString(), operator, note, at);
  }

  public void reconcileExternalPublished(
      String platform, String externalPostId, String operator, String note, Instant at) {
    requireReconciliationState();
    validateReconciliation(operator, note, at);
    if (platform == null
        || platform.isBlank()
        || externalPostId == null
        || externalPostId.isBlank()
        || externalPostId.length() > 255) {
      throw new IllegalArgumentException(
          "Valid provider platform and external post id are required");
    }
    providerPlatform = platform;
    providerPostId = externalPostId;
    telegramMessageId = "TELEGRAM".equals(platform) ? parseTelegramId(externalPostId) : null;
    status = PublicationStatus.PUBLISHED;
    publishedAt = at;
    applyReconciliation(operator, note, at);
    lastErrorCode = null;
    nextRetryAt = null;
  }

  public void reconcileNotDelivered(String operator, String reason, Instant at) {
    requireReconciliationState();
    validateReconciliation(operator, reason, at);
    status = PublicationStatus.FAILED;
    telegramMessageId = null;
    providerPostId = null;
    publishedAt = null;
    lastErrorCode = "MANUALLY_CONFIRMED_NOT_DELIVERED";
    nextRetryAt = null;
    applyReconciliation(operator, reason, at);
  }

  private void requireReconciliationState() {
    if (status != PublicationStatus.DELIVERY_UNKNOWN && status != PublicationStatus.SENDING) {
      throw new IllegalStateException("Only uncertain publications can be reconciled");
    }
  }

  private void validateReconciliation(String operator, String note, Instant at) {
    if (at == null) {
      throw new IllegalArgumentException("Reconciliation timestamp is required");
    }
    if (operator == null || operator.isBlank() || operator.trim().length() > 120) {
      throw new IllegalArgumentException("A valid operator is required");
    }
    if (note == null || note.isBlank() || note.trim().length() > 1000) {
      throw new IllegalArgumentException("A reconciliation note is required");
    }
  }

  private void applyReconciliation(String operator, String note, Instant at) {
    reconciledBy = operator.trim();
    reconciliationNote = note.trim();
    reconciledAt = at;
  }

  private Long parseTelegramId(String value) {
    try {
      return value == null ? null : Long.valueOf(value);
    } catch (NumberFormatException exception) {
      return null;
    }
  }

  public Long getId() {
    return id;
  }

  public ContentDraft getDraft() {
    return draft;
  }

  public String getChannelId() {
    return channelId;
  }

  public PublicationStatus getStatus() {
    return status;
  }

  public Instant getScheduledAt() {
    return scheduledAt;
  }

  public Instant getNextRetryAt() {
    return nextRetryAt;
  }

  public int getAttemptCount() {
    return attemptCount;
  }

  public int getRetryCycleAttemptCount() {
    return attemptCount - retryCycleStartAttempt;
  }

  public Long getTelegramMessageId() {
    return telegramMessageId;
  }

  public String getProviderPostId() {
    return providerPostId;
  }

  public String getProviderPlatform() {
    return providerPlatform;
  }

  public Instant getPublishedAt() {
    return publishedAt;
  }

  public String getLastErrorCode() {
    return lastErrorCode;
  }

  public String getReconciledBy() {
    return reconciledBy;
  }

  public Instant getReconciledAt() {
    return reconciledAt;
  }

  public String getReconciliationNote() {
    return reconciliationNote;
  }
}
