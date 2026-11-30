package com.h2football.module.masterdata.domain.model;

import jakarta.persistence.*;
import com.h2football.shared.persistence.AuditableEntity;
import java.time.Instant;

@Entity
@Table(name = "countries")
public class Country extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "iso_code", nullable = false, length = 2, unique = true)
  private String isoCode;

  @Column(nullable = false, length = 120, unique = true)
  private String name;

  protected Country() {}

  public Country(String isoCode, String name) {
    this.isoCode = isoCode;
    this.name = name;
  }

  public Long getId() {
    return id;
  }

  public String getIsoCode() {
    return isoCode;
  }

  public String getName() {
    return name;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
