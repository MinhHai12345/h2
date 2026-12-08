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

  @Column(name = "attempt_count", nullable = false)
  private int attemptCount;

  @Column(name = "telegram_message_id")
  private Long telegramMessageId;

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
    if (status != PublicationStatus.PENDING
        && status != PublicationStatus.FAILED
        && status != PublicationStatus.SCHEDULED) {
      throw new IllegalStateException("Publication is not eligible for a new attempt");
    }
    status = PublicationStatus.SENDING;
    return ++attemptCount;
  }

  public void complete(
      PublicationStatus resultStatus,
      Long messageId,
      String errorCode,
      Instant completedAt) {
    if (status != PublicationStatus.SENDING) {
      throw new IllegalStateException("Publication is not currently sending");
    }
    if (completedAt == null) {
      throw new IllegalArgumentException("completedAt is required");
    }
    if (resultStatus != PublicationStatus.PUBLISHED
        && resultStatus != PublicationStatus.FAILED
        && resultStatus != PublicationStatus.DELIVERY_UNKNOWN) {
      throw new IllegalArgumentException("Invalid attempt result");
    }
    if (resultStatus == PublicationStatus.PUBLISHED && (messageId == null || messageId <= 0)) {
      throw new IllegalArgumentException("A valid Telegram message id is required");
    }
    this.status = resultStatus;
    this.telegramMessageId = messageId;
    this.publishedAt = resultStatus == PublicationStatus.PUBLISHED ? completedAt : null;
    this.lastErrorCode = errorCode;
  }

  public void reschedule(Instant nextScheduledAt) {
    if (status != PublicationStatus.CANCELLED || attemptCount != 0) {
      throw new IllegalStateException("Only a cancelled, unstarted publication can be rescheduled");
    }
    if (nextScheduledAt == null || !nextScheduledAt.isAfter(Instant.now())) {
      throw new IllegalArgumentException("scheduledAt must be in the future");
    }
    scheduledAt = nextScheduledAt;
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
    requireReconciliationState();
    if (messageId == null || messageId <= 0) {
      throw new IllegalArgumentException("A valid Telegram message id is required");
    }
    validateReconciliation(operator, note, at);
    this.telegramMessageId = messageId;
    this.status = PublicationStatus.PUBLISHED;
    this.publishedAt = at;
    applyReconciliation(operator, note, at);
    this.lastErrorCode = null;
  }

  public void reconcileNotDelivered(String operator, String reason, Instant at) {
    requireReconciliationState();
    validateReconciliation(operator, reason, at);
    this.status = PublicationStatus.FAILED;
    this.telegramMessageId = null;
    this.publishedAt = null;
    this.lastErrorCode = "MANUALLY_CONFIRMED_NOT_DELIVERED";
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
    this.reconciledBy = operator.trim();
    this.reconciliationNote = note.trim();
    this.reconciledAt = at;
  }

  public Long getId() { return id; }
  public ContentDraft getDraft() { return draft; }
  public String getChannelId() { return channelId; }
  public PublicationStatus getStatus() { return status; }
  public Instant getScheduledAt() { return scheduledAt; }
  public int getAttemptCount() { return attemptCount; }
  public Long getTelegramMessageId() { return telegramMessageId; }
  public Instant getPublishedAt() { return publishedAt; }
  public String getLastErrorCode() { return lastErrorCode; }
  public String getReconciledBy() { return reconciledBy; }
  public Instant getReconciledAt() { return reconciledAt; }
  public String getReconciliationNote() { return reconciliationNote; }
}
