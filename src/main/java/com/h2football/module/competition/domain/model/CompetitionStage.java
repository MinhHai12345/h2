package com.h2football.module.competition.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.masterdata.domain.model.Season;
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "competition_stages", uniqueConstraints = {
    @UniqueConstraint(name = "uk_competition_stage_season_code", columnNames = {"season_id", "stage_code"})
}, indexes = @Index(name = "idx_competition_stage_season_order", columnList = "season_id, display_order"))
public class CompetitionStage extends AuditableEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "season_id", nullable = false)
  private Season season;

  @Column(name = "stage_code", nullable = false, length = 60)
  private String code;

  @Column(nullable = false, length = 120)
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(name = "stage_type", nullable = false, length = 30)
  private CompetitionStageType type;

  @Column(name = "display_order", nullable = false)
  private int displayOrder;

  @Column(name = "start_date")
  private LocalDate startDate;

  @Column(name = "end_date")
  private LocalDate endDate;

  protected CompetitionStage() {}

  public CompetitionStage(Season season, String code, String name, CompetitionStageType type,
      int displayOrder, LocalDate startDate, LocalDate endDate) {
    if (season == null || type == null) throw new IllegalArgumentException("season and type are required");
    this.season = season;
    this.code = required(code, 60, "code");
    this.name = required(name, 120, "name");
    if (displayOrder < 0) throw new IllegalArgumentException("displayOrder cannot be negative");
    validateDates(startDate, endDate);
    this.type = type;
    this.displayOrder = displayOrder;
    this.startDate = startDate;
    this.endDate = endDate;
  }

  public void update(String name, CompetitionStageType type, int displayOrder,
      LocalDate startDate, LocalDate endDate) {
    if (name != null && !name.isBlank()) this.name = required(name, 120, "name");
    if (type != null) this.type = type;
    if (displayOrder < 0) throw new IllegalArgumentException("displayOrder cannot be negative");
    validateDates(startDate, endDate);
    this.displayOrder = displayOrder;
    this.startDate = startDate;
    this.endDate = endDate;
  }

  private static void validateDates(LocalDate start, LocalDate end) {
    if (start != null && end != null && end.isBefore(start))
      throw new IllegalArgumentException("endDate cannot be before startDate");
  }
  private static String required(String value, int max, String field) {
    if (value == null || value.isBlank() || value.trim().length() > max)
      throw new IllegalArgumentException(field + " is required and must not exceed " + max + " characters");
    return value.trim();
  }
  public Long getId() { return id; }
  public Season getSeason() { return season; }
  public String getCode() { return code; }
  public String getName() { return name; }
  public CompetitionStageType getType() { return type; }
  public int getDisplayOrder() { return displayOrder; }
  public LocalDate getStartDate() { return startDate; }
  public LocalDate getEndDate() { return endDate; }
}
