package com.h2football.module.publication.domain.model;

import com.h2football.entity.AuditableEntity;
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

@Entity
@Table(
    name = "editorial_experiment_variants",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_editorial_experiment_variant_key",
            columnNames = {"experiment_id", "variant_key"}))
public class EditorialExperimentVariant extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "experiment_id", nullable = false)
  private EditorialExperiment experiment;

  @Column(name = "variant_key", nullable = false, length = 40)
  private String variantKey;

  @Column(nullable = false, length = 120)
  private String name;

  @Column(length = 1000)
  private String description;

  protected EditorialExperimentVariant() {}

  public EditorialExperimentVariant(
      EditorialExperiment experiment, String variantKey, String name, String description) {
    if (experiment == null) {
      throw new IllegalArgumentException("experiment is required");
    }
    this.experiment = experiment;
    this.variantKey = required(variantKey, "variantKey", 40);
    this.name = required(name, "name", 120);
    this.description =
        description == null || description.isBlank()
            ? null
            : required(description, "description", 1000);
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

  public EditorialExperiment getExperiment() {
    return experiment;
  }

  public String getVariantKey() {
    return variantKey;
  }

  public String getName() {
    return name;
  }

  public String getDescription() {
    return description;
  }
}
