package com.h2football.module.masterdata.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "venues")
public class Venue extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 180)
  private String name;

  @Column(length = 180, unique = true)
  private String slug;

  private Integer capacity;

  @Column(name = "surface_type", length = 40)
  private String surfaceType;

  @Column(name = "opened_year")
  private Integer openedYear;

  private Double latitude;
  private Double longitude;

  @Column(name = "image_url", length = 500)
  private String imageUrl;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  protected Venue() {}

  public Venue(String name) {
    this.name = required(name, 180);
  }

  public void updateProfile(
      String name,
      String slug,
      Integer capacity,
      String surfaceType,
      Integer openedYear,
      Double latitude,
      Double longitude,
      String imageUrl,
      Boolean active) {
    this.name = merge(name, this.name, 180);
    this.slug = merge(slug, this.slug, 180);
    if (capacity != null) {
      if (capacity < 0) throw new IllegalArgumentException("capacity cannot be negative");
      this.capacity = capacity;
    }
    this.surfaceType = merge(surfaceType, this.surfaceType, 40);
    if (openedYear != null) this.openedYear = openedYear;
    if (latitude != null) {
      if (latitude < -90 || latitude > 90) throw new IllegalArgumentException("Invalid latitude");
      this.latitude = latitude;
    }
    if (longitude != null) {
      if (longitude < -180 || longitude > 180)
        throw new IllegalArgumentException("Invalid longitude");
      this.longitude = longitude;
    }
    this.imageUrl = merge(imageUrl, this.imageUrl, 500);
    if (active != null) this.active = active;
  }

  private static String required(String value, int max) {
    String normalized = merge(value, null, max);
    if (normalized == null) throw new IllegalArgumentException("Venue name is required");
    return normalized;
  }

  private static String merge(String incoming, String current, int max) {
    if (incoming == null || incoming.isBlank()) return current;
    String value = incoming.trim();
    if (value.length() > max) throw new IllegalArgumentException("Venue field exceeds " + max);
    return value;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public String getSlug() {
    return slug;
  }

  public Integer getCapacity() {
    return capacity;
  }

  public String getSurfaceType() {
    return surfaceType;
  }

  public Integer getOpenedYear() {
    return openedYear;
  }

  public Double getLatitude() {
    return latitude;
  }

  public Double getLongitude() {
    return longitude;
  }

  public String getImageUrl() {
    return imageUrl;
  }

  public boolean isActive() {
    return active;
  }
}
