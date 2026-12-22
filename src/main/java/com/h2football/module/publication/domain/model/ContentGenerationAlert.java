package com.h2football.module.publication.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(
    name = "content_generation_alerts",
    indexes = {
      @Index(name = "idx_content_generation_alert_status", columnList = "status,last_detected_at"),
      @Index(
          name = "idx_content_generation_alert_severity",
          columnList = "severity,last_detected_at")
    })
public class ContentGenerationAlert extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "alert_code", nullable = false, unique = true, length = 100)
  private String alertCode;

  @Column(nullable = false, length = 16)
  private String severity;

  @Column(nullable = false, length = 500)
  private String message;

  @Column(nullable = false, length = 1000)
  private String recommendation;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private ContentGenerationAlertStatus status = ContentGenerationAlertStatus.OPEN;

  @Column(name = "first_detected_at", nullable = false)
  private Instant firstDetectedAt;

  @Column(name = "last_detected_at", nullable = false)
  private Instant lastDetectedAt;

  @Column(name = "occurrence_count", nullable = false)
  private long occurrenceCount = 1;

  @Column(name = "acknowledged_by", length = 120)
  private String acknowledgedBy;

  @Column(name = "acknowledged_at")
  private Instant acknowledgedAt;

  @Column(name = "resolved_by", length = 120)
  private String resolvedBy;

  @Column(name = "resolved_at")
  private Instant resolvedAt;

  @Version private long version;

  protected ContentGenerationAlert() {}

  public ContentGenerationAlert(
      String alertCode,
      String severity,
      String message,
      String recommendation,
      Instant detectedAt) {
    if (alertCode == null
        || alertCode.isBlank()
        || alertCode.length() > 100
        || severity == null
        || severity.isBlank()
        || severity.length() > 16
        || message == null
        || message.isBlank()
        || message.length() > 500
        || recommendation == null
        || recommendation.isBlank()
        || recommendation.length() > 1000
        || detectedAt == null) {
      throw new IllegalArgumentException("Valid alert details and detection time are required");
    }
    this.alertCode = alertCode.trim();
    this.severity = severity.trim().toUpperCase();
    this.message = message.trim();
    this.recommendation = recommendation.trim();
    this.firstDetectedAt = detectedAt;
    this.lastDetectedAt = detectedAt;
  }

  public void recordDetection(
      String newSeverity, String newMessage, String newRecommendation, Instant detectedAt) {
    if (detectedAt == null
        || newSeverity == null
        || newSeverity.isBlank()
        || newSeverity.trim().length() > 16
        || newMessage == null
        || newMessage.isBlank()
        || newMessage.trim().length() > 500
        || newRecommendation == null
        || newRecommendation.isBlank()
        || newRecommendation.trim().length() > 1000) {
      throw new IllegalArgumentException("Valid detection details are required");
    }
    if (status == ContentGenerationAlertStatus.RESOLVED) {
      status = ContentGenerationAlertStatus.OPEN;
      firstDetectedAt = detectedAt;
      occurrenceCount = 0;
      acknowledgedBy = null;
      acknowledgedAt = null;
      resolvedBy = null;
      resolvedAt = null;
    }
    severity = newSeverity.trim().toUpperCase();
    message = newMessage.trim();
    recommendation = newRecommendation.trim();
    lastDetectedAt = detectedAt;
    occurrenceCount = Math.addExact(occurrenceCount, 1);
  }

  public void acknowledge(String operator, Instant at) {
    requireOperator(operator);
    if (at == null || status == ContentGenerationAlertStatus.RESOLVED) {
      throw new IllegalStateException("Only an active alert can be acknowledged");
    }
    status = ContentGenerationAlertStatus.ACKNOWLEDGED;
    acknowledgedBy = operator.trim();
    acknowledgedAt = at;
  }

  public void resolve(String operator, Instant at) {
    requireOperator(operator);
    if (at == null || status == ContentGenerationAlertStatus.RESOLVED) {
      throw new IllegalStateException("Only an active alert can be resolved");
    }
    status = ContentGenerationAlertStatus.RESOLVED;
    resolvedBy = operator.trim();
    resolvedAt = at;
  }

  private static void requireOperator(String operator) {
    if (operator == null || operator.isBlank() || operator.trim().length() > 120) {
      throw new IllegalArgumentException("A valid operator is required");
    }
  }

  public Long getId() {
    return id;
  }

  public String getAlertCode() {
    return alertCode;
  }

  public String getSeverity() {
    return severity;
  }

  public String getMessage() {
    return message;
  }

  public String getRecommendation() {
    return recommendation;
  }

  public ContentGenerationAlertStatus getStatus() {
    return status;
  }

  public Instant getFirstDetectedAt() {
    return firstDetectedAt;
  }

  public Instant getLastDetectedAt() {
    return lastDetectedAt;
  }

  public long getOccurrenceCount() {
    return occurrenceCount;
  }

  public String getAcknowledgedBy() {
    return acknowledgedBy;
  }

  public Instant getAcknowledgedAt() {
    return acknowledgedAt;
  }

  public String getResolvedBy() {
    return resolvedBy;
  }

  public Instant getResolvedAt() {
    return resolvedAt;
  }
}
