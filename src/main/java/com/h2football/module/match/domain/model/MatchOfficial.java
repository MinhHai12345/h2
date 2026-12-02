package com.h2football.module.match.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.persistence.*;

@Entity
@Table(name = "match_officials", uniqueConstraints = @UniqueConstraint(
    name = "uk_match_official_role_source", columnNames = {"match_id", "official_role", "provider", "external_id"}))
public class MatchOfficial extends AuditableEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "match_id", nullable = false)
  private Match match;
  @Column(name = "official_name", nullable = false, length = 160)
  private String name;
  @Column(name = "official_role", nullable = false, length = 40)
  private String role;
  @Enumerated(EnumType.STRING)
  @Column(length = 40)
  private Provider provider;
  @Column(name = "external_id", length = 120)
  private String externalId;
  @Column(name = "display_order", nullable = false)
  private int displayOrder;

  protected MatchOfficial() {}
  public MatchOfficial(Match match, String name, String role, Provider provider, String externalId, int displayOrder) {
    if (match == null || name == null || name.isBlank() || role == null || role.isBlank())
      throw new IllegalArgumentException("match, name and role are required");
    if (displayOrder < 0) throw new IllegalArgumentException("displayOrder cannot be negative");
    this.match = match; this.name = name.trim(); this.role = role.trim().toUpperCase();
    this.provider = provider; this.externalId = externalId == null || externalId.isBlank() ? null : externalId.trim();
    this.displayOrder = displayOrder;
  }
  public Long getId() { return id; }
  public Match getMatch() { return match; }
  public String getName() { return name; }
  public String getRole() { return role; }
  public Provider getProvider() { return provider; }
  public String getExternalId() { return externalId; }
  public int getDisplayOrder() { return displayOrder; }
}
