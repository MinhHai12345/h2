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
@Table(name = "editorial_experiments")
public class EditorialExperiment extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 160)
  private String title;

  @Column(nullable = false, length = 2000)
  private String hypothesis;

  @Column(name = "channel_id", nullable = false, length = 160)
  private String channelId;

  @Column(name = "minimum_sample_size", nullable = false)
  private int minimumSampleSize;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 24)
  private EditorialExperimentStatus status;

  @Column(name = "started_at")
  private Instant startedAt;

  @Column(name = "completed_at")
  private Instant completedAt;

  protected EditorialExperiment() {}

  public EditorialExperiment(
      String title, String hypothesis, String channelId, int minimumSampleSize) {
    this.title = required(title, "title", 160);
    this.hypothesis = required(hypothesis, "hypothesis", 2000);
    this.channelId = required(channelId, "channelId", 160);
    if (minimumSampleSize < 2 || minimumSampleSize > 10000) {
      throw new IllegalArgumentException("minimumSampleSize must be between 2 and 10000");
    }
    this.minimumSampleSize = minimumSampleSize;
    this.status = EditorialExperimentStatus.DRAFT;
  }

  public void start(Instant at, int variantCount) {
    if (status != EditorialExperimentStatus.DRAFT || variantCount < 2 || at == null) {
      throw new IllegalStateException("A draft experiment with at least two variants is required");
    }
    status = EditorialExperimentStatus.RUNNING;
    startedAt = at;
  }

  public void complete(Instant at) {
    if (status != EditorialExperimentStatus.RUNNING || at == null || at.isBefore(startedAt)) {
      throw new IllegalStateException("Only a running experiment can be completed");
    }
    status = EditorialExperimentStatus.COMPLETED;
    completedAt = at;
  }

  public void archive() {
    if (status != EditorialExperimentStatus.COMPLETED) {
      throw new IllegalStateException("Only a completed experiment can be archived");
    }
    status = EditorialExperimentStatus.ARCHIVED;
  }

  private static String required(String value, String field, int maxLength) {
    if (value == null || value.isBlank() || value.trim().length() > maxLength) {
      throw new IllegalArgumentException(field + " is invalid");
    }
    return value.trim();
  }

  public Long getId() {
    return id;
  }

  public String getTitle() {
    return title;
  }

  public String getHypothesis() {
    return hypothesis;
  }

  public String getChannelId() {
    return channelId;
  }

  public int getMinimumSampleSize() {
    return minimumSampleSize;
  }

  public EditorialExperimentStatus getStatus() {
    return status;
  }

  public Instant getStartedAt() {
    return startedAt;
  }

  public Instant getCompletedAt() {
    return completedAt;
  }
}
