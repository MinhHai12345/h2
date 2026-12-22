package com.h2football.module.publication.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.content.domain.model.ContentDraft;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
    name = "editorial_experiment_assignments",
    uniqueConstraints = {
      @UniqueConstraint(
          name = "uk_editorial_experiment_draft",
          columnNames = {"experiment_id", "draft_id"}),
      @UniqueConstraint(
          name = "uk_editorial_experiment_request",
          columnNames = {"experiment_id", "request_key"}),
      @UniqueConstraint(
          name = "uk_editorial_experiment_sequence",
          columnNames = {"experiment_id", "allocation_sequence"})
    })
public class EditorialExperimentAssignment extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "experiment_id", nullable = false)
  private EditorialExperiment experiment;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "draft_id", nullable = false)
  private ContentDraft draft;

  @Column(name = "variant_key", nullable = false, length = 40)
  private String variantKey;

  @Column(name = "assigned_at", nullable = false)
  private Instant assignedAt;

  @Column(name = "request_key", length = 100)
  private String requestKey;

  @Column(name = "allocation_sequence")
  private Long allocationSequence;

  @Column(name = "allocation_algorithm_version", length = 40)
  private String allocationAlgorithmVersion;

  @Column(name = "allocation_counts_before", columnDefinition = "TEXT")
  private String allocationCountsBefore;

  protected EditorialExperimentAssignment() {}

  public EditorialExperimentAssignment(
      EditorialExperiment experiment, ContentDraft draft, String variantKey, Instant assignedAt) {
    this(experiment, draft, variantKey, assignedAt, null, null, null, null);
  }

  public EditorialExperimentAssignment(
      EditorialExperiment experiment,
      ContentDraft draft,
      String variantKey,
      Instant assignedAt,
      String requestKey,
      Long allocationSequence,
      String allocationAlgorithmVersion,
      String allocationCountsBefore) {
    if (experiment == null || draft == null || draft.getId() == null || assignedAt == null) {
      throw new IllegalArgumentException("Persisted draft, experiment and assignedAt are required");
    }
    if (variantKey == null || variantKey.isBlank() || variantKey.trim().length() > 40) {
      throw new IllegalArgumentException("variantKey is invalid");
    }
    if (requestKey != null && (requestKey.isBlank() || requestKey.trim().length() > 100)) {
      throw new IllegalArgumentException("requestKey is invalid");
    }
    if (allocationSequence != null && allocationSequence <= 0) {
      throw new IllegalArgumentException("allocationSequence must be positive");
    }
    this.experiment = experiment;
    this.draft = draft;
    this.variantKey = variantKey.trim();
    this.assignedAt = assignedAt;
    this.requestKey = requestKey == null ? null : requestKey.trim();
    this.allocationSequence = allocationSequence;
    this.allocationAlgorithmVersion = allocationAlgorithmVersion;
    this.allocationCountsBefore = allocationCountsBefore;
  }

  public Long getId() {
    return id;
  }

  public EditorialExperiment getExperiment() {
    return experiment;
  }

  public ContentDraft getDraft() {
    return draft;
  }

  public String getVariantKey() {
    return variantKey;
  }

  public Instant getAssignedAt() {
    return assignedAt;
  }

  public String getRequestKey() {
    return requestKey;
  }

  public Long getAllocationSequence() {
    return allocationSequence;
  }

  public String getAllocationAlgorithmVersion() {
    return allocationAlgorithmVersion;
  }

  public String getAllocationCountsBefore() {
    return allocationCountsBefore;
  }
}
