package com.h2football.module.masterdata.domain.model;

import com.h2football.shared.persistence.AuditableEntity;
import jakarta.persistence.*;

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

  protected League() {}

  public League(String code, String name) {
    this.code = code;
    this.name = name;
  }

  public Long getId() { return id; }
  public String getCode() { return code; }
  public String getName() { return name; }
}
