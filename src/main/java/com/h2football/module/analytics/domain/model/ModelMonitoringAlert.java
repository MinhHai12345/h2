package com.h2football.module.analytics.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "model_monitoring_alerts",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_model_monitoring_alert_key",
            columnNames = {"season_id", "provider", "model_version", "metric_key"}))
public class ModelMonitoringAlert extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "season_id", nullable = false)
  private Long seasonId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private Provider provider;

  @Column(name = "model_version", nullable = false, length = 40)
  private String modelVersion;

  @Column(name = "metric_key", nullable = false, length = 40)
  private String metricKey;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private ModelMonitoringAlertStatus status;

  @Column(name = "first_detected_at", nullable = false)
  private Instant firstDetectedAt;

  @Column(name = "last_detected_at", nullable = false)
  private Instant lastDetectedAt;

  @Column(name = "acknowledged_at")
  private Instant acknowledgedAt;

  @Column(name = "acknowledged_by", length = 100)
  private String acknowledgedBy;

  @Column(name = "resolved_at")
  private Instant resolvedAt;

  @Column(name = "resolved_by", length = 100)
  private String resolvedBy;

  @Column(name = "latest_baseline_value", precision = 16, scale = 8)
  private java.math.BigDecimal latestBaselineValue;

  @Column(name = "latest_recent_value", precision = 16, scale = 8)
  private java.math.BigDecimal latestRecentValue;

  @Column(name = "latest_increase_percent", precision = 16, scale = 8)
  private java.math.BigDecimal latestIncreasePercent;

  protected ModelMonitoringAlert() {}

  public ModelMonitoringAlert(
      Long seasonId,
      Provider provider,
      String modelVersion,
      String metricKey,
      java.math.BigDecimal baseline,
      java.math.BigDecimal recent,
      java.math.BigDecimal increase,
      Instant detectedAt) {
    if (seasonId == null
        || seasonId <= 0
        || provider == null
        || modelVersion == null
        || modelVersion.isBlank()
        || metricKey == null
        || metricKey.isBlank()
        || detectedAt == null) {
      throw new IllegalArgumentException("Alert identity and detection time are required");
    }
    this.seasonId = seasonId;
    this.provider = provider;
    this.modelVersion = modelVersion;
    this.metricKey = metricKey;
    this.status = ModelMonitoringAlertStatus.OPEN;
    this.firstDetectedAt = detectedAt;
    this.lastDetectedAt = detectedAt;
    updateMetrics(baseline, recent, increase);
  }

  public void recordDetection(
      java.math.BigDecimal baseline,
      java.math.BigDecimal recent,
      java.math.BigDecimal increase,
      Instant detectedAt) {
    if (status == ModelMonitoringAlertStatus.RESOLVED) {
      status = ModelMonitoringAlertStatus.OPEN;
      acknowledgedAt = null;
      acknowledgedBy = null;
      resolvedAt = null;
      resolvedBy = null;
    }
    lastDetectedAt = detectedAt;
    updateMetrics(baseline, recent, increase);
  }

  public void acknowledge(String actor, Instant at) {
    requireActor(actor, at);
    if (status != ModelMonitoringAlertStatus.OPEN) {
      throw new IllegalStateException("Only open alerts can be acknowledged");
    }
    status = ModelMonitoringAlertStatus.ACKNOWLEDGED;
    acknowledgedBy = actor.trim();
    acknowledgedAt = at;
  }

  public void resolve(String actor, Instant at) {
    requireActor(actor, at);
    if (status == ModelMonitoringAlertStatus.RESOLVED) {
      throw new IllegalStateException("Alert is already resolved");
    }
    status = ModelMonitoringAlertStatus.RESOLVED;
    resolvedBy = actor.trim();
    resolvedAt = at;
  }

  private void updateMetrics(
      java.math.BigDecimal baseline, java.math.BigDecimal recent, java.math.BigDecimal increase) {
    latestBaselineValue = baseline;
    latestRecentValue = recent;
    latestIncreasePercent = increase;
  }

  private void requireActor(String actor, Instant at) {
    if (actor == null || actor.isBlank() || actor.trim().length() > 100 || at == null) {
      throw new IllegalArgumentException("Valid actor and timestamp are required");
    }
  }

  public Long getId() {
    return id;
  }

  public Long getSeasonId() {
    return seasonId;
  }

  public Provider getProvider() {
    return provider;
  }

  public String getModelVersion() {
    return modelVersion;
  }

  public String getMetricKey() {
    return metricKey;
  }

  public ModelMonitoringAlertStatus getStatus() {
    return status;
  }

  public Instant getFirstDetectedAt() {
    return firstDetectedAt;
  }

  public Instant getLastDetectedAt() {
    return lastDetectedAt;
  }

  public Instant getAcknowledgedAt() {
    return acknowledgedAt;
  }

  public String getAcknowledgedBy() {
    return acknowledgedBy;
  }

  public Instant getResolvedAt() {
    return resolvedAt;
  }

  public String getResolvedBy() {
    return resolvedBy;
  }

  public java.math.BigDecimal getLatestBaselineValue() {
    return latestBaselineValue;
  }

  public java.math.BigDecimal getLatestRecentValue() {
    return latestRecentValue;
  }

  public java.math.BigDecimal getLatestIncreasePercent() {
    return latestIncreasePercent;
  }
}
