package com.h2football.module.identity.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.*;

@Entity
@Table(
    name = "provider_entity_aliases",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_provider_entity_alias_value",
            columnNames = {"external_identity_id", "alias_type", "normalized_value"}))
public class ProviderEntityAlias extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "external_identity_id", nullable = false)
  private ExternalIdentity externalIdentity;

  @Enumerated(EnumType.STRING)
  @Column(name = "alias_type", nullable = false, length = 30)
  private AliasType aliasType;

  @Column(name = "alias_value", nullable = false, length = 500)
  private String aliasValue;

  @Column(name = "normalized_value", nullable = false, length = 500)
  private String normalizedValue;

  @Column(length = 12)
  private String language;

  @Column(name = "is_primary", nullable = false)
  private boolean primary;

  protected ProviderEntityAlias() {}

  public ProviderEntityAlias(
      ExternalIdentity externalIdentity,
      AliasType aliasType,
      String aliasValue,
      String normalizedValue,
      String language,
      boolean primary) {
    if (externalIdentity == null || aliasType == null)
      throw new IllegalArgumentException("externalIdentity and aliasType are required");
    if (aliasValue == null
        || aliasValue.isBlank()
        || normalizedValue == null
        || normalizedValue.isBlank())
      throw new IllegalArgumentException("aliasValue and normalizedValue are required");
    this.externalIdentity = externalIdentity;
    this.aliasType = aliasType;
    this.aliasValue = aliasValue.trim();
    this.normalizedValue = normalizedValue;
    this.language = language == null || language.isBlank() ? null : language.trim();
    this.primary = primary;
  }

  public Long getId() {
    return id;
  }

  public ExternalIdentity getExternalIdentity() {
    return externalIdentity;
  }

  public AliasType getAliasType() {
    return aliasType;
  }

  public String getAliasValue() {
    return aliasValue;
  }

  public String getNormalizedValue() {
    return normalizedValue;
  }

  public String getLanguage() {
    return language;
  }

  public boolean isPrimary() {
    return primary;
  }
}
