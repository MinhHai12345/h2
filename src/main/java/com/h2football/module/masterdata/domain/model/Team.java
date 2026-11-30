package com.h2football.module.masterdata.domain.model;

import com.h2football.shared.persistence.AuditableEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "teams")
public class Team extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 160)
  private String name;

  protected Team() {}

  public Team(String name) {
    this.name = name;
  }

  public Long getId() { return id; }
  public String getName() { return name; }
}
