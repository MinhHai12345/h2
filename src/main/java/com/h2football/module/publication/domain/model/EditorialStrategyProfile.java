package com.h2football.module.publication.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "editorial_strategy_profiles")
public class EditorialStrategyProfile extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "report_from", nullable = false)
  private Instant reportFrom;

  @Column(name = "report_to", nullable = false)
  private Instant reportTo;

  @Column(name = "minimum_sample_size", nullable = false)
  private int minimumSampleSize;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private EditorialStrategyProfileStatus status;

  @Column(name = "payload_json", nullable = false, columnDefinition = "TEXT")
  private String payloadJson;

  @Column(name = "activated_by", length = 120)
  private String activatedBy;

  @Column(name = "activated_at")
  private Instant activatedAt;

  protected EditorialStrategyProfile() {}

  public EditorialStrategyProfile(
      Instant reportFrom, Instant reportTo, int minimumSampleSize, String payloadJson) {
    if (reportFrom == null || reportTo == null || !reportFrom.isBefore(reportTo)) {
      throw new IllegalArgumentException("A valid reporting window is required");
    }
    if (minimumSampleSize < 1 || minimumSampleSize > 10000) {
      throw new IllegalArgumentException("minimumSampleSize must be between 1 and 10000");
    }
    if (payloadJson == null || payloadJson.isBlank()) {
      throw new IllegalArgumentException("payloadJson is required");
    }
    this.reportFrom = reportFrom;
    this.reportTo = reportTo;
    this.minimumSampleSize = minimumSampleSize;
    this.payloadJson = payloadJson;
    this.status = EditorialStrategyProfileStatus.DRAFT;
  }

  public void activate(String reviewer, Instant at) {
    if (status != EditorialStrategyProfileStatus.DRAFT) {
      throw new IllegalStateException("Only a draft strategy profile can be activated");
    }
    if (reviewer == null || reviewer.isBlank() || reviewer.trim().length() > 120 || at == null) {
      throw new IllegalArgumentException("A valid reviewer and activation time are required");
    }
    this.activatedBy = reviewer.trim();
    this.activatedAt = at;
    this.status = EditorialStrategyProfileStatus.ACTIVE;
  }

  public void archive() {
    if (status != EditorialStrategyProfileStatus.ACTIVE) {
      throw new IllegalStateException("Only an active strategy profile can be archived");
    }
    this.status = EditorialStrategyProfileStatus.ARCHIVED;
  }

  public Long getId() {
    return id;
  }

  public Instant getReportFrom() {
    return reportFrom;
  }

  public Instant getReportTo() {
    return reportTo;
  }

  public int getMinimumSampleSize() {
    return minimumSampleSize;
  }

  public EditorialStrategyProfileStatus getStatus() {
    return status;
  }

  public String getPayloadJson() {
    return payloadJson;
  }

  public String getActivatedBy() {
    return activatedBy;
  }

  public Instant getActivatedAt() {
    return activatedAt;
  }
}
