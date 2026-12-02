package com.h2football.module.competition.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "competition_groups", uniqueConstraints = {
    @UniqueConstraint(name = "uk_competition_group_stage_code", columnNames = {"stage_id", "group_code"})
})
public class CompetitionGroup extends AuditableEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "stage_id", nullable = false)
  private CompetitionStage stage;

  @Column(name = "group_code", nullable = false, length = 40)
  private String code;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(name = "display_order", nullable = false)
  private int displayOrder;

  protected CompetitionGroup() {}

  public CompetitionGroup(CompetitionStage stage, String code, String name, int displayOrder) {
    if (stage == null) throw new IllegalArgumentException("stage is required");
    if (displayOrder < 0) throw new IllegalArgumentException("displayOrder cannot be negative");
    this.stage = stage;
    this.code = required(code, 40);
    this.name = required(name, 100);
    this.displayOrder = displayOrder;
  }
  private static String required(String value, int max) {
    if (value == null || value.isBlank() || value.trim().length() > max)
      throw new IllegalArgumentException("Required text must not exceed " + max + " characters");
    return value.trim();
  }
  public Long getId() { return id; }
  public CompetitionStage getStage() { return stage; }
  public String getCode() { return code; }
  public String getName() { return name; }
  public int getDisplayOrder() { return displayOrder; }
}
