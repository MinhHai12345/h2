package com.h2football.module.content.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(
    name = "content_generation_runs",
    indexes = {
      @Index(name = "idx_content_generation_runs_created", columnList = "created_at"),
      @Index(name = "idx_content_generation_runs_draft", columnList = "draft_id, created_at")
    })
public class ContentGenerationRun extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "draft_id", nullable = false)
  private ContentDraft draft;

  @Column(nullable = false, length = 24)
  private String status;

  @Column(length = 80)
  private String provider;

  @Column(length = 120)
  private String model;

  @Column(name = "prompt_tokens")
  private Integer promptTokens;

  @Column(name = "completion_tokens")
  private Integer completionTokens;

  @Column(name = "latency_millis", nullable = false)
  private long latencyMillis;

  @Column(name = "estimated_cost_usd", precision = 12, scale = 6)
  private BigDecimal estimatedCostUsd;

  @Column(name = "quality_score")
  private Integer qualityScore;

  @Column(name = "failure_code", length = 80)
  private String failureCode;

  protected ContentGenerationRun() {}

  public ContentGenerationRun(
      ContentDraft draft,
      String status,
      String provider,
      String model,
      Integer promptTokens,
      Integer completionTokens,
      long latencyMillis,
      BigDecimal estimatedCostUsd,
      Integer qualityScore,
      String failureCode) {
    if (draft == null
        || status == null
        || status.isBlank()
        || status.trim().length() > 24
        || latencyMillis < 0) {
      throw new IllegalArgumentException(
          "Draft, valid status and non-negative latency are required");
    }
    if (provider != null && provider.length() > 80
        || model != null && model.length() > 120
        || failureCode != null && failureCode.length() > 80) {
      throw new IllegalArgumentException("Generation metadata exceeds its storage limit");
    }
    if (promptTokens != null && promptTokens < 0
        || completionTokens != null && completionTokens < 0) {
      throw new IllegalArgumentException("Token usage cannot be negative");
    }
    if (estimatedCostUsd != null && estimatedCostUsd.signum() < 0) {
      throw new IllegalArgumentException("Estimated cost cannot be negative");
    }
    if (qualityScore != null && (qualityScore < 0 || qualityScore > 100)) {
      throw new IllegalArgumentException("Quality score must be between 0 and 100");
    }
    this.draft = draft;
    this.status = status.trim().toUpperCase(java.util.Locale.ROOT);
    this.provider = provider;
    this.model = model;
    this.promptTokens = promptTokens;
    this.completionTokens = completionTokens;
    this.latencyMillis = latencyMillis;
    this.estimatedCostUsd = estimatedCostUsd;
    this.qualityScore = qualityScore;
    this.failureCode = failureCode;
  }

  public Long getId() {
    return id;
  }

  public String getStatus() {
    return status;
  }

  public String getProvider() {
    return provider;
  }

  public String getModel() {
    return model;
  }

  public Integer getPromptTokens() {
    return promptTokens;
  }

  public Integer getCompletionTokens() {
    return completionTokens;
  }

  public long getLatencyMillis() {
    return latencyMillis;
  }

  public BigDecimal getEstimatedCostUsd() {
    return estimatedCostUsd;
  }

  public Integer getQualityScore() {
    return qualityScore;
  }

  public String getFailureCode() {
    return failureCode;
  }
}
