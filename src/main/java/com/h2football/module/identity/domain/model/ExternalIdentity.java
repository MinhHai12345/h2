package com.h2football.module.identity.domain.model;

import com.h2football.shared.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "external_identities",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_external_identity_source",
            columnNames = {"resource_type", "provider", "external_id"}))
public class ExternalIdentity extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Enumerated(EnumType.STRING)
  @Column(name = "resource_type", nullable = false, length = 30)
  private ResourceType resourceType;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private Provider provider;

  @Column(name = "external_id", nullable = false, length = 120)
  private String externalId;

  @Column(name = "canonical_id", nullable = false)
  private Long canonicalId;

  @Column(name = "slug", length = 160)
  private String slug;

  @Column(name = "category_slug", length = 160)
  private String categorySlug;

  protected ExternalIdentity() {}

  public ExternalIdentity(
      ResourceType resourceType, Provider provider, String externalId, Long canonicalId) {
    this.resourceType = resourceType;
    this.provider = provider;
    this.externalId = externalId;
    this.canonicalId = canonicalId;
  }

  public Long getId() {
    return id;
  }

  public ResourceType getResourceType() {
    return resourceType;
  }

  public Provider getProvider() {
    return provider;
  }

  public String getExternalId() {
    return externalId;
  }

  public Long getCanonicalId() {
    return canonicalId;
  }

  public String getSlug() {
    return slug;
  }

  public String getCategorySlug() {
    return categorySlug;
  }

  public void updateSlugs(String slug, String categorySlug) {
    if (slug != null && !slug.isBlank()) {
      this.slug = slug.trim();
    }
    if (categorySlug != null && !categorySlug.isBlank()) {
      this.categorySlug = categorySlug.trim();
    }
  }
}
