package com.h2football.module.identity.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.*;

@Entity
@Table(
    name = "entity_aliases",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_entity_alias_canonical",
            columnNames = {"resource_type", "canonical_id", "alias_type", "normalized_alias"}))
public class EntityAlias extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Enumerated(EnumType.STRING)
  @Column(name = "resource_type", nullable = false, length = 30)
  private ResourceType resourceType;

  @Column(name = "canonical_id", nullable = false)
  private Long canonicalId;

  @Enumerated(EnumType.STRING)
  @Column(name = "alias_type", nullable = false, length = 30)
  private AliasType aliasType;

  @Column(nullable = false, length = 180)
  private String alias;

  @Column(name = "normalized_alias", nullable = false, length = 180)
  private String normalizedAlias;

  @Column(length = 12)
  private String language;

  @Column(name = "is_preferred", nullable = false)
  private boolean preferred;

  protected EntityAlias() {}

  public EntityAlias(
      ResourceType resourceType,
      Long canonicalId,
      AliasType aliasType,
      String alias,
      String normalizedAlias,
      String language,
      boolean preferred) {
    if (resourceType == null || canonicalId == null || canonicalId <= 0 || aliasType == null)
      throw new IllegalArgumentException(
          "resourceType, positive canonicalId and aliasType are required");
    if (alias == null || alias.isBlank() || normalizedAlias == null || normalizedAlias.isBlank())
      throw new IllegalArgumentException("alias and normalizedAlias are required");
    this.resourceType = resourceType;
    this.canonicalId = canonicalId;
    this.aliasType = aliasType;
    this.alias = alias.trim();
    this.normalizedAlias = normalizedAlias;
    this.language = language == null || language.isBlank() ? null : language.trim();
    this.preferred = preferred;
  }

  public Long getId() {
    return id;
  }

  public ResourceType getResourceType() {
    return resourceType;
  }

  public Long getCanonicalId() {
    return canonicalId;
  }

  public AliasType getAliasType() {
    return aliasType;
  }

  public String getAlias() {
    return alias;
  }

  public String getNormalizedAlias() {
    return normalizedAlias;
  }

  public String getLanguage() {
    return language;
  }

  public boolean isPreferred() {
    return preferred;
  }
}
