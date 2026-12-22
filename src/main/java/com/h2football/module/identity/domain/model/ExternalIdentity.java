package com.h2football.module.identity.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.*;
import java.time.Instant;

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

  @Column(name = "external_url", length = 500)
  private String externalUrl;

  @Column(name = "first_seen_at")
  private Instant firstSeenAt;

  @Column(name = "last_seen_at")
  private Instant lastSeenAt;

  @Column(name = "mapping_status", nullable = false, length = 20)
  private String mappingStatus = "VERIFIED";

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  protected ExternalIdentity() {}

  public ExternalIdentity(
      ResourceType resourceType, Provider provider, String externalId, Long canonicalId) {
    if (resourceType == null || provider == null || canonicalId == null || canonicalId <= 0)
      throw new IllegalArgumentException(
          "Valid resourceType, provider and canonicalId are required");
    if (externalId == null || externalId.isBlank())
      throw new IllegalArgumentException("externalId must not be blank");
    this.resourceType = resourceType;
    this.provider = provider;
    this.externalId = externalId.trim();
    this.canonicalId = canonicalId;
    this.firstSeenAt = Instant.now();
    this.lastSeenAt = this.firstSeenAt;
  }

  public void updateSlugs(String slug, String categorySlug) {
    if (slug != null && !slug.isBlank()) this.slug = slug.trim();
    if (categorySlug != null && !categorySlug.isBlank()) this.categorySlug = categorySlug.trim();
    this.lastSeenAt = Instant.now();
  }

  public void updateSourceMetadata(String externalUrl, String mappingStatus, Boolean active) {
    if (externalUrl != null && !externalUrl.isBlank()) this.externalUrl = externalUrl.trim();
    if (mappingStatus != null && !mappingStatus.isBlank()) {
      String normalized = mappingStatus.trim().toUpperCase();
      if (!java.util.Set.of("VERIFIED", "PENDING", "CONFLICTED", "RETIRED").contains(normalized))
        throw new IllegalArgumentException("Unsupported mapping status: " + mappingStatus);
      this.mappingStatus = normalized;
    }
    if (active != null) this.active = active;
    this.lastSeenAt = Instant.now();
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

  public String getExternalUrl() {
    return externalUrl;
  }

  public Instant getFirstSeenAt() {
    return firstSeenAt;
  }

  public Instant getLastSeenAt() {
    return lastSeenAt;
  }

  public String getMappingStatus() {
    return mappingStatus;
  }

  public boolean isActive() {
    return active;
  }
}
