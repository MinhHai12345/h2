package com.h2football.module.analytics.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "model_monitoring_runs",
    indexes =
        @Index(name = "idx_model_monitoring_run_season_time", columnList = "season_id, checked_at"))
public class ModelMonitoringRun extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "season_id", nullable = false)
  private Long seasonId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private Provider provider;

  @Column(name = "model_version", length = 40)
  private String modelVersion;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private ModelMonitoringStatus status;

  @Column(name = "window_size", nullable = false)
  private int windowSize;

  @Column(name = "threshold_percent", nullable = false, precision = 8, scale = 3)
  private BigDecimal thresholdPercent;

  @Column(name = "evaluated_match_count", nullable = false)
  private int evaluatedMatchCount;

  @Column(name = "brier_baseline", precision = 16, scale = 8)
  private BigDecimal brierBaseline;

  @Column(name = "brier_recent", precision = 16, scale = 8)
  private BigDecimal brierRecent;

  @Column(name = "brier_increase_percent", precision = 16, scale = 8)
  private BigDecimal brierIncreasePercent;

  @Column(name = "goal_mae_baseline", precision = 16, scale = 8)
  private BigDecimal goalMaeBaseline;

  @Column(name = "goal_mae_recent", precision = 16, scale = 8)
  private BigDecimal goalMaeRecent;

  @Column(name = "goal_mae_increase_percent", precision = 16, scale = 8)
  private BigDecimal goalMaeIncreasePercent;

  @Column(name = "checked_at", nullable = false)
  private Instant checkedAt;

  protected ModelMonitoringRun() {}

  public ModelMonitoringRun(
      Long seasonId,
      Provider provider,
      String modelVersion,
      ModelMonitoringStatus status,
      int windowSize,
      BigDecimal thresholdPercent,
      int evaluatedMatchCount,
      BigDecimal brierBaseline,
      BigDecimal brierRecent,
      BigDecimal brierIncreasePercent,
      BigDecimal goalMaeBaseline,
      BigDecimal goalMaeRecent,
      BigDecimal goalMaeIncreasePercent,
      Instant checkedAt) {
    if (seasonId == null
        || seasonId <= 0
        || provider == null
        || status == null
        || windowSize < 2
        || thresholdPercent == null
        || evaluatedMatchCount < 0
        || checkedAt == null) {
      throw new IllegalArgumentException("Valid model monitoring run data is required");
    }
    this.seasonId = seasonId;
    this.provider = provider;
    this.modelVersion = modelVersion;
    this.status = status;
    this.windowSize = windowSize;
    this.thresholdPercent = thresholdPercent;
    this.evaluatedMatchCount = evaluatedMatchCount;
    this.brierBaseline = brierBaseline;
    this.brierRecent = brierRecent;
    this.brierIncreasePercent = brierIncreasePercent;
    this.goalMaeBaseline = goalMaeBaseline;
    this.goalMaeRecent = goalMaeRecent;
    this.goalMaeIncreasePercent = goalMaeIncreasePercent;
    this.checkedAt = checkedAt;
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

  public ModelMonitoringStatus getStatus() {
    return status;
  }

  public int getWindowSize() {
    return windowSize;
  }

  public BigDecimal getThresholdPercent() {
    return thresholdPercent;
  }

  public int getEvaluatedMatchCount() {
    return evaluatedMatchCount;
  }

  public BigDecimal getBrierBaseline() {
    return brierBaseline;
  }

  public BigDecimal getBrierRecent() {
    return brierRecent;
  }

  public BigDecimal getBrierIncreasePercent() {
    return brierIncreasePercent;
  }

  public BigDecimal getGoalMaeBaseline() {
    return goalMaeBaseline;
  }

  public BigDecimal getGoalMaeRecent() {
    return goalMaeRecent;
  }

  public BigDecimal getGoalMaeIncreasePercent() {
    return goalMaeIncreasePercent;
  }

  public Instant getCheckedAt() {
    return checkedAt;
  }
}
