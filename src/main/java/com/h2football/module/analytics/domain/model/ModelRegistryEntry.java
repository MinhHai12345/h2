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
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
    name = "model_registry_entries",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_model_registry_provider_version",
            columnNames = {"provider", "model_version"}),
    indexes = @Index(name = "idx_model_registry_provider_status", columnList = "provider, status"))
public class ModelRegistryEntry extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private Provider provider;

  @Column(name = "model_version", nullable = false, length = 40)
  private String modelVersion;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private ModelRegistryStatus status;

  @Column(length = 500)
  private String description;

  @Column(name = "promoted_at")
  private Instant promotedAt;

  @Column(name = "retired_at")
  private Instant retiredAt;

  protected ModelRegistryEntry() {}

  public ModelRegistryEntry(Provider provider, String modelVersion, String description) {
    if (provider == null) throw new IllegalArgumentException("provider is required");
    if (modelVersion == null || modelVersion.isBlank() || modelVersion.trim().length() > 40) {
      throw new IllegalArgumentException("modelVersion must contain 1 to 40 characters");
    }
    if (description != null && description.trim().length() > 500) {
      throw new IllegalArgumentException("description must not exceed 500 characters");
    }
    this.provider = provider;
    this.modelVersion = modelVersion.trim();
    this.description = normalizeDescription(description);
    this.status = ModelRegistryStatus.CHALLENGER;
  }

  public void promote(Instant promotedAt) {
    if (status != ModelRegistryStatus.CHALLENGER || promotedAt == null) {
      throw new IllegalStateException("Only a challenger can be promoted");
    }
    activate(promotedAt);
  }

  public void restoreAsChampion(Instant activatedAt) {
    if (status != ModelRegistryStatus.RETIRED || activatedAt == null) {
      throw new IllegalStateException("Only a retired model can be restored");
    }
    activate(activatedAt);
  }

  private void activate(Instant activatedAt) {
    this.status = ModelRegistryStatus.CHAMPION;
    this.promotedAt = activatedAt;
    this.retiredAt = null;
  }

  public void retire(Instant retiredAt) {
    if (status != ModelRegistryStatus.CHAMPION || retiredAt == null) {
      throw new IllegalStateException("Only the current champion can be retired");
    }
    this.status = ModelRegistryStatus.RETIRED;
    this.retiredAt = retiredAt;
  }

  private String normalizeDescription(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }

  public Long getId() {
    return id;
  }

  public Provider getProvider() {
    return provider;
  }

  public String getModelVersion() {
    return modelVersion;
  }

  public ModelRegistryStatus getStatus() {
    return status;
  }

  public String getDescription() {
    return description;
  }

  public Instant getPromotedAt() {
    return promotedAt;
  }

  public Instant getRetiredAt() {
    return retiredAt;
  }
}
