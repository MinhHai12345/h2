package com.h2football.module.competition.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "competition_rounds", uniqueConstraints = {
    @UniqueConstraint(name = "uk_competition_round_stage_code", columnNames = {"stage_id", "round_code"})
}, indexes = @Index(name = "idx_competition_round_stage_order", columnList = "stage_id, round_number"))
public class CompetitionRound extends AuditableEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "stage_id", nullable = false)
  private CompetitionStage stage;

  @Column(name = "round_code", nullable = false, length = 60)
  private String code;

  @Column(nullable = false, length = 120)
  private String name;

  @Column(name = "round_number", nullable = false)
  private int roundNumber;

  @Column(name = "start_date")
  private LocalDate startDate;

  @Column(name = "end_date")
  private LocalDate endDate;

  protected CompetitionRound() {}

  public CompetitionRound(CompetitionStage stage, String code, String name, int roundNumber,
      LocalDate startDate, LocalDate endDate) {
    if (stage == null) throw new IllegalArgumentException("stage is required");
    if (roundNumber < 1) throw new IllegalArgumentException("roundNumber must be positive");
    validateDates(startDate, endDate);
    this.stage = stage;
    this.code = required(code, 60);
    this.name = required(name, 120);
    this.roundNumber = roundNumber;
    this.startDate = startDate;
    this.endDate = endDate;
  }
  private static void validateDates(LocalDate start, LocalDate end) {
    if (start != null && end != null && end.isBefore(start))
      throw new IllegalArgumentException("endDate cannot be before startDate");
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
  public int getRoundNumber() { return roundNumber; }
  public LocalDate getStartDate() { return startDate; }
  public LocalDate getEndDate() { return endDate; }
}
