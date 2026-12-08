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
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_editorial_experiment_draft",
            columnNames = {"experiment_id", "draft_id"}))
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

  protected EditorialExperimentAssignment() {}

  public EditorialExperimentAssignment(
      EditorialExperiment experiment, ContentDraft draft, String variantKey, Instant assignedAt) {
    if (experiment == null || draft == null || draft.getId() == null || assignedAt == null) {
      throw new IllegalArgumentException("Persisted draft, experiment and assignedAt are required");
    }
    if (variantKey == null || variantKey.isBlank() || variantKey.trim().length() > 40) {
      throw new IllegalArgumentException("variantKey is invalid");
    }
    this.experiment = experiment;
    this.draft = draft;
    this.variantKey = variantKey.trim();
    this.assignedAt = assignedAt;
  }

  public Long getId() { return id; }
  public EditorialExperiment getExperiment() { return experiment; }
  public ContentDraft getDraft() { return draft; }
  public String getVariantKey() { return variantKey; }
  public Instant getAssignedAt() { return assignedAt; }
}
