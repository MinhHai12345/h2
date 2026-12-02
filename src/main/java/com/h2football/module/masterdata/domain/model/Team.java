package com.h2football.module.masterdata.domain.model;

import com.h2football.shared.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "teams")
public class Team extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 160)
  private String name;

  @Column(length = 80, unique = true)
  private String code;

  @Column(name = "short_name", length = 80)
  private String shortName;

  @Column(name = "display_name", length = 160)
  private String displayName;

  @Column(length = 180, unique = true)
  private String slug;

  @Column(length = 20)
  private String abbreviation;

  @Column(name = "logo_url", length = 500)
  private String logoUrl;

  @Column(name = "team_type", length = 30)
  private String teamType = "CLUB";

  @Column(length = 20)
  private String gender;

  @Column(name = "founded_year")
  private Integer foundedYear;

  @Column(name = "venue_id")
  private Long venueId;

  @Column(length = 300)
  private String website;

  @Column(name = "primary_color", length = 20)
  private String primaryColor;

  @Column(name = "secondary_color", length = 20)
  private String secondaryColor;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  protected Team() {}

  public Team(String name) {
    this.name = required(name, "name", 160);
    this.displayName = this.name;
  }

  public void updateProfile(
      String name,
      String code,
      String shortName,
      String displayName,
      String slug,
      String abbreviation,
      String logoUrl,
      String teamType,
      String gender,
      Integer foundedYear,
      Long venueId,
      String website,
      String primaryColor,
      String secondaryColor,
      Boolean active) {
    this.name = optional(name, 160, this.name);
    this.code = optional(code, 80, this.code);
    this.shortName = optional(shortName, 80, this.shortName);
    this.displayName = optional(displayName, 160, this.displayName);
    this.slug = optional(slug, 180, this.slug);
    this.abbreviation = optional(abbreviation, 20, this.abbreviation);
    this.logoUrl = optional(logoUrl, 500, this.logoUrl);
    this.teamType = optional(teamType, 30, this.teamType);
    this.gender = optional(gender, 20, this.gender);
    if (foundedYear != null) {
      if (foundedYear < 1800 || foundedYear > 2200)
        throw new IllegalArgumentException("foundedYear is outside the supported range");
      this.foundedYear = foundedYear;
    }
    if (venueId != null && venueId > 0) this.venueId = venueId;
    this.website = optional(website, 300, this.website);
    this.primaryColor = optional(primaryColor, 20, this.primaryColor);
    this.secondaryColor = optional(secondaryColor, 20, this.secondaryColor);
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

  public Long getId() { return id; }
  public String getName() { return name; }
  public String getCode() { return code; }
  public String getShortName() { return shortName; }
  public String getDisplayName() { return displayName; }
  public String getSlug() { return slug; }
  public String getAbbreviation() { return abbreviation; }
  public String getLogoUrl() { return logoUrl; }
  public String getTeamType() { return teamType; }
  public String getGender() { return gender; }
  public Integer getFoundedYear() { return foundedYear; }
  public Long getVenueId() { return venueId; }
  public String getWebsite() { return website; }
  public String getPrimaryColor() { return primaryColor; }
  public String getSecondaryColor() { return secondaryColor; }
  public boolean isActive() { return active; }
}
