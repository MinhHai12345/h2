package com.h2football.module.player.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "players")
public class Player extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 120)
  private String name;

  @Column(name = "short_name", length = 80)
  private String shortName;

  @Column(length = 120)
  private String slug;

  @Column(length = 40)
  private String position;

  @Column(name = "first_name", length = 80)
  private String firstName;

  @Column(name = "last_name", length = 80)
  private String lastName;

  @Column(name = "known_name", length = 120)
  private String knownName;

  @Column(length = 80)
  private String nationality;

  @Column(name = "date_of_birth")
  private LocalDate dateOfBirth;

  @Column(name = "height_cm")
  private Integer heightCm;

  @Column(name = "weight_kg", precision = 5, scale = 2)
  private BigDecimal weightKg;

  @Column(name = "preferred_foot", length = 10)
  private String preferredFoot;

  @Column(name = "primary_position", length = 40)
  private String primaryPosition;

  @Column(name = "secondary_position", length = 40)
  private String secondaryPosition;

  @Column(name = "photo_url", length = 500)
  private String photoUrl;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  protected Player() {}

  public Player(String name, String shortName, String slug, String position) {
    updateProfile(name, shortName, slug, position);
  }

  public void updateProfile(String name, String shortName, String slug, String position) {
    this.name = required(name, 120);
    this.shortName = merge(this.shortName, shortName, 80);
    this.slug = merge(this.slug, slug, 120);
    this.position = merge(this.position, position, 40);
    if (this.primaryPosition == null) this.primaryPosition = this.position;
  }

  public void updateDetails(
      String firstName,
      String lastName,
      String knownName,
      LocalDate dateOfBirth,
      Integer heightCm,
      BigDecimal weightKg,
      String preferredFoot,
      String primaryPosition,
      String secondaryPosition,
      String photoUrl,
      Boolean active) {
    this.firstName = merge(this.firstName, firstName, 80);
    this.lastName = merge(this.lastName, lastName, 80);
    this.knownName = merge(this.knownName, knownName, 120);
    if (dateOfBirth != null) {
      if (dateOfBirth.isAfter(LocalDate.now()))
        throw new IllegalArgumentException("dateOfBirth cannot be in the future");
      this.dateOfBirth = dateOfBirth;
    }
    if (heightCm != null) {
      if (heightCm < 100 || heightCm > 250)
        throw new IllegalArgumentException("heightCm is outside the supported range");
      this.heightCm = heightCm;
    }
    if (weightKg != null) {
      if (weightKg.compareTo(BigDecimal.valueOf(30)) < 0
          || weightKg.compareTo(BigDecimal.valueOf(250)) > 0)
        throw new IllegalArgumentException("weightKg is outside the supported range");
      this.weightKg = weightKg;
    }
    this.preferredFoot = merge(this.preferredFoot, preferredFoot, 10);
    this.primaryPosition = merge(this.primaryPosition, primaryPosition, 40);
    this.secondaryPosition = merge(this.secondaryPosition, secondaryPosition, 40);
    this.photoUrl = merge(this.photoUrl, photoUrl, 500);
    if (active != null) this.active = active;
  }

  public void updateProviderDetails(
      String firstName,
      String lastName,
      LocalDate dateOfBirth,
      Integer heightCm,
      BigDecimal weightKg,
      String preferredFoot,
      String nationality,
      String primaryPosition,
      String secondaryPosition,
      String photoUrl) {
    updateDetails(
        firstName,
        lastName,
        null,
        dateOfBirth,
        heightCm,
        weightKg,
        preferredFoot,
        primaryPosition,
        secondaryPosition,
        photoUrl,
        null);
    this.nationality = merge(this.nationality, nationality, 80);
  }

  private static String required(String value, int max) {
    String normalized = merge(null, value, max);
    if (normalized == null) throw new IllegalArgumentException("Player name is required");
    return normalized;
  }

  private static String merge(String existing, String incoming, int max) {
    if (incoming == null || incoming.isBlank()) return existing;
    String normalized = incoming.trim();
    if (normalized.length() > max)
      throw new IllegalArgumentException("Player field exceeds " + max + " characters");
    return normalized;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public String getShortName() {
    return shortName;
  }

  public String getSlug() {
    return slug;
  }

  public String getPosition() {
    return position;
  }

  public String getFirstName() {
    return firstName;
  }

  public String getLastName() {
    return lastName;
  }

  public String getKnownName() {
    return knownName;
  }

  public String getNationality() {
    return nationality;
  }

  public LocalDate getDateOfBirth() {
    return dateOfBirth;
  }

  public Integer getHeightCm() {
    return heightCm;
  }

  public BigDecimal getWeightKg() {
    return weightKg;
  }

  public String getPreferredFoot() {
    return preferredFoot;
  }

  public String getPrimaryPosition() {
    return primaryPosition;
  }

  public String getSecondaryPosition() {
    return secondaryPosition;
  }

  public String getPhotoUrl() {
    return photoUrl;
  }

  public boolean isActive() {
    return active;
  }
}
