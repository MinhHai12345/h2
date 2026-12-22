package com.h2football.module.masterdata.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "leagues")
public class League extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 80, unique = true)
  private String code;

  @Column(nullable = false, length = 160)
  private String name;

  @Column(name = "short_name", length = 80)
  private String shortName;

  @Column(name = "display_name", length = 160)
  private String displayName;

  @Column(length = 180, unique = true)
  private String slug;

  @Column(name = "logo_url", length = 500)
  private String logoUrl;

  @Column(length = 500)
  private String description;

  @Column(name = "competition_type", length = 40)
  private String competitionType;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  protected League() {}

  public League(String code, String name) {
    this.code = required(code, "code", 80);
    this.name = required(name, "name", 160);
    this.displayName = this.name;
  }

  public void updateProfile(
      String name,
      String shortName,
      String displayName,
      String slug,
      String logoUrl,
      String description,
      String competitionType,
      Boolean active) {
    this.name = optional(name, 160, this.name);
    this.shortName = optional(shortName, 80, this.shortName);
    this.displayName = optional(displayName, 160, this.displayName);
    this.slug = optional(slug, 180, this.slug);
    this.logoUrl = optional(logoUrl, 500, this.logoUrl);
    this.description = optional(description, 500, this.description);
    this.competitionType = optional(competitionType, 40, this.competitionType);
    if (active != null) this.active = active;
  }

  private static String required(String value, String field, int max) {
    String normalized = optional(value, max, null);
    if (normalized == null) throw new IllegalArgumentException(field + " must not be blank");
    return normalized;
  }

  private static String optional(String value, int max, String current) {
    if (value == null || value.isBlank()) return current;
    String normalized = value.trim();
    if (normalized.length() > max)
      throw new IllegalArgumentException("Value exceeds " + max + " characters");
    return normalized;
  }

  public Long getId() {
    return id;
  }

  public String getCode() {
    return code;
  }

  public String getName() {
    return name;
  }

  public String getShortName() {
    return shortName;
  }

  public String getDisplayName() {
    return displayName;
  }

  public String getSlug() {
    return slug;
  }

  public String getLogoUrl() {
    return logoUrl;
  }

  public String getDescription() {
    return description;
  }

  public String getCompetitionType() {
    return competitionType;
  }

  public boolean isActive() {
    return active;
  }
}
