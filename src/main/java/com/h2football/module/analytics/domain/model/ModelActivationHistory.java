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
import java.time.Instant;

@Entity
@Table(
    name = "model_activation_history",
    indexes = {
      @Index(name = "idx_model_activation_provider_time", columnList = "provider, activated_at")
    })
public class ModelActivationHistory extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40, updatable = false)
  private Provider provider;

  @Column(name = "previous_model_version", length = 40, updatable = false)
  private String previousModelVersion;

  @Column(name = "active_model_version", nullable = false, length = 40, updatable = false)
  private String activeModelVersion;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20, updatable = false)
  private ModelActivationAction action;

  @Column(nullable = false, length = 100, updatable = false)
  private String actor;

  @Column(nullable = false, length = 1000, updatable = false)
  private String reason;

  @Column(name = "season_id", updatable = false)
  private Long seasonId;

  @Column(name = "evaluated_match_sample_size", updatable = false)
  private Integer evaluatedMatchSampleSize;

  @Column(name = "activated_at", nullable = false, updatable = false)
  private Instant activatedAt;

  protected ModelActivationHistory() {}

  public ModelActivationHistory(
      Provider provider,
      String previousModelVersion,
      String activeModelVersion,
      ModelActivationAction action,
      String actor,
      String reason,
      Long seasonId,
      Integer evaluatedMatchSampleSize,
      Instant activatedAt) {
    if (provider == null
        || activeModelVersion == null
        || activeModelVersion.isBlank()
        || action == null
        || actor == null
        || actor.isBlank()
        || reason == null
        || reason.isBlank()
        || activatedAt == null) {
      throw new IllegalArgumentException("Activation history fields are required");
    }
    if (actor.trim().length() > 100 || reason.trim().length() > 1000) {
      throw new IllegalArgumentException("Actor or reason exceeds the supported length");
    }
    this.provider = provider;
    this.previousModelVersion = previousModelVersion;
    this.activeModelVersion = activeModelVersion;
    this.action = action;
    this.actor = actor.trim();
    this.reason = reason.trim();
    this.seasonId = seasonId;
    this.evaluatedMatchSampleSize = evaluatedMatchSampleSize;
    this.activatedAt = activatedAt;
  }

  public Long getId() {
    return id;
  }

  public Provider getProvider() {
    return provider;
  }

  public String getPreviousModelVersion() {
    return previousModelVersion;
  }

  public String getActiveModelVersion() {
    return activeModelVersion;
  }

  public ModelActivationAction getAction() {
    return action;
  }

  public String getActor() {
    return actor;
  }

  public String getReason() {
    return reason;
  }

  public Long getSeasonId() {
    return seasonId;
  }

  public Integer getEvaluatedMatchSampleSize() {
    return evaluatedMatchSampleSize;
  }

  public Instant getActivatedAt() {
    return activatedAt;
  }
}
