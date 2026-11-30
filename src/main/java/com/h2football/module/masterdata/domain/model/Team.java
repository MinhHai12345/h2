package com.h2football.module.masterdata.domain.model;

import jakarta.persistence.*;
import com.h2football.shared.persistence.AuditableEntity;
import java.time.Instant;

@Entity
@Table(
    name = "teams",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_teams_country_name",
            columnNames = {"country_id", "name"}))
public class Team extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 160)
  private String name;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "country_id", nullable = false)
  private Country country;

  protected Team() {}

  public Team(String name, Country country) {
    this.name = name;
    this.country = country;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public Country getCountry() {
    return country;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
