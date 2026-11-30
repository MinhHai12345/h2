package com.h2football.module.player.domain.model;

import com.h2football.shared.persistence.AuditableEntity;
import jakarta.persistence.*;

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

  @Column(length = 10)
  private String position;

  protected Player() {}

  public Player(String name, String shortName, String slug, String position) {
    updateProfile(name, shortName, slug, position);
  }

  public void updateProfile(String name, String shortName, String slug, String position) {
    String normalizedName = normalize(name, 120);
    if (normalizedName == null) throw new IllegalArgumentException("Player name is required");
    this.name = normalizedName;
    this.shortName = merge(this.shortName, shortName, 80);
    this.slug = merge(this.slug, slug, 120);
    this.position = merge(this.position, position, 10);
  }

  private String merge(String existing, String incoming, int max) {
    String normalized = normalize(incoming, max);
    return normalized == null ? existing : normalized;
  }

  private String normalize(String value, int max) {
    if (value == null || value.isBlank()) return null;
    String result = value.trim();
    if (result.length() > max)
      throw new IllegalArgumentException("Player field exceeds " + max + " characters");
    return result;
  }

  public Long getId() { return id; }
  public String getName() { return name; }
  public String getShortName() { return shortName; }
  public String getSlug() { return slug; }
  public String getPosition() { return position; }
}
