package com.h2football.module.publication.domain.model;

import com.h2football.entity.AuditableEntity;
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
    name = "publication_attempts",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_publication_attempt_number",
            columnNames = {"publication_id", "attempt_number"}))
public class PublicationAttempt extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "publication_id", nullable = false)
  private Publication publication;

  @Column(name = "attempt_number", nullable = false)
  private int attemptNumber;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private PublicationAttemptStatus status;

  @Column(name = "requested_at", nullable = false)
  private Instant requestedAt;

  @Column(name = "completed_at")
  private Instant completedAt;

  @Column(name = "http_status")
  private Integer httpStatus;

  @Column(name = "telegram_message_id")
  private Long telegramMessageId;

  @Column(name = "provider_post_id", length = 255)
  private String providerPostId;

  @Column(name = "provider_platform", length = 32)
  private String providerPlatform;

  @Column(name = "error_code", length = 80)
  private String errorCode;

  @Column(name = "response_summary", length = 500)
  private String responseSummary;

  protected PublicationAttempt() {}

  public PublicationAttempt(Publication publication, int attemptNumber, Instant requestedAt) {
    if (publication == null || attemptNumber <= 0 || requestedAt == null) {
      throw new IllegalArgumentException("Publication attempt metadata is incomplete");
    }
    this.publication = publication;
    this.attemptNumber = attemptNumber;
    this.status = PublicationAttemptStatus.STARTED;
    this.requestedAt = requestedAt;
  }

  public void complete(
      PublicationAttemptStatus resultStatus,
      Instant completedAt,
      Integer httpStatus,
      Long telegramMessageId,
      String errorCode,
      String responseSummary) {
    if (resultStatus == PublicationAttemptStatus.PUBLISHED
        && (telegramMessageId == null || telegramMessageId <= 0)) {
      throw new IllegalArgumentException("A valid Telegram message id is required");
    }
    completeExternal(
        resultStatus,
        completedAt,
        httpStatus,
        "TELEGRAM",
        telegramMessageId == null ? null : telegramMessageId.toString(),
        errorCode,
        responseSummary);
    this.telegramMessageId = telegramMessageId;
  }

  public void completeExternal(
      PublicationAttemptStatus resultStatus,
      Instant completedAt,
      Integer httpStatus,
      String platform,
      String externalPostId,
      String errorCode,
      String responseSummary) {
    if (status != PublicationAttemptStatus.STARTED
        && status != PublicationAttemptStatus.DELIVERY_UNKNOWN) {
      throw new IllegalStateException("Publication attempt is already complete");
    }
    if (resultStatus == null
        || resultStatus == PublicationAttemptStatus.STARTED
        || resultStatus == PublicationAttemptStatus.DELIVERY_UNKNOWN
        || completedAt == null
        || platform == null
        || platform.isBlank()) {
      throw new IllegalArgumentException("A definitive attempt result and provider are required");
    }
    if (resultStatus == PublicationAttemptStatus.PUBLISHED
        && (externalPostId == null || externalPostId.isBlank())) {
      throw new IllegalArgumentException("A delivered attempt requires an external post id");
    }
    this.status = resultStatus;
    this.completedAt = completedAt;
    this.httpStatus = httpStatus;
    this.providerPlatform = platform;
    this.providerPostId = externalPostId;
    this.telegramMessageId = "TELEGRAM".equals(platform) ? parseTelegramId(externalPostId) : null;
    this.errorCode = trim(errorCode, 80);
    this.responseSummary = trim(responseSummary, 500);
  }

  public void markDeliveryUnknown(
      Instant completedAt, Integer httpStatus, String errorCode, String responseSummary) {
    markDeliveryUnknown(completedAt, httpStatus, "TELEGRAM", errorCode, responseSummary);
  }

  public void markDeliveryUnknown(
      Instant completedAt,
      Integer httpStatus,
      String platform,
      String errorCode,
      String responseSummary) {
    if (status != PublicationAttemptStatus.STARTED
        || completedAt == null
        || platform == null
        || platform.isBlank()) {
      throw new IllegalStateException(
          "Only a started attempt with a provider can become uncertain");
    }
    this.status = PublicationAttemptStatus.DELIVERY_UNKNOWN;
    this.completedAt = completedAt;
    this.httpStatus = httpStatus;
    this.providerPlatform = platform;
    this.providerPostId = null;
    this.telegramMessageId = null;
    this.errorCode = trim(errorCode, 80);
    this.responseSummary = trim(responseSummary, 500);
  }

  private Long parseTelegramId(String value) {
    try {
      return value == null ? null : Long.valueOf(value);
    } catch (NumberFormatException exception) {
      return null;
    }
  }

  private static String trim(String value, int maxLength) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String normalized = value.trim();
    return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength);
  }

  public Long getId() {
    return id;
  }

  public Publication getPublication() {
    return publication;
  }

  public int getAttemptNumber() {
    return attemptNumber;
  }

  public PublicationAttemptStatus getStatus() {
    return status;
  }

  public Instant getRequestedAt() {
    return requestedAt;
  }

  public Instant getCompletedAt() {
    return completedAt;
  }

  public Integer getHttpStatus() {
    return httpStatus;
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

  public String getErrorCode() {
    return errorCode;
  }

  public String getResponseSummary() {
    return responseSummary;
  }
}
