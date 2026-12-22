package com.h2football.module.masterdata.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "coaches")
public class Coach extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 160)
  private String name;

  @Column(name = "short_name", length = 80)
  private String shortName;

  @Column(length = 180, unique = true)
  private String slug;

  @Column(name = "date_of_birth")
  private LocalDate dateOfBirth;

  @Column(name = "photo_url", length = 500)
  private String photoUrl;

  @Column(name = "preferred_formation", length = 20)
  private String preferredFormation;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  protected Coach() {}

  public Coach(String name) {
    this.name = required(name, 160);
  }

  public void updateProfile(
      String name,
      String shortName,
      String slug,
      LocalDate dateOfBirth,
      String photoUrl,
      String preferredFormation,
      Boolean active) {
    this.name = merge(name, this.name, 160);
    this.shortName = merge(shortName, this.shortName, 80);
    this.slug = merge(slug, this.slug, 180);
    if (dateOfBirth != null) {
      if (dateOfBirth.isAfter(LocalDate.now()))
        throw new IllegalArgumentException("dateOfBirth cannot be in the future");
      this.dateOfBirth = dateOfBirth;
    }
    this.photoUrl = merge(photoUrl, this.photoUrl, 500);
    this.preferredFormation = merge(preferredFormation, this.preferredFormation, 20);
    if (active != null) this.active = active;
  }

  private static String required(String value, int max) {
    String result = merge(value, null, max);
    if (result == null) throw new IllegalArgumentException("Coach name is required");
    return result;
  }

  private static String merge(String incoming, String current, int max) {
    if (incoming == null || incoming.isBlank()) return current;
    String value = incoming.trim();
    if (value.length() > max) throw new IllegalArgumentException("Coach field exceeds " + max);
    return value;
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

  public LocalDate getDateOfBirth() {
    return dateOfBirth;
  }

  public String getPhotoUrl() {
    return photoUrl;
  }

  public String getPreferredFormation() {
    return preferredFormation;
  }

  public boolean isActive() {
    return active;
  }
}
