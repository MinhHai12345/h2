package com.h2football.module.masterdata.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;

@Entity
@Table(
    name = "coach_team_memberships",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_coach_team_membership_start",
            columnNames = {"coach_id", "team_id", "start_date"}))
public class CoachTeamMembership extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "coach_id", nullable = false)
  private Coach coach;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "team_id", nullable = false)
  private Team team;

  @Column(nullable = false, length = 30)
  private String role;

  @Column(name = "start_date", nullable = false)
  private LocalDate startDate;

  @Column(name = "end_date")
  private LocalDate endDate;

  @Column(name = "is_current", nullable = false)
  private boolean current;

  protected CoachTeamMembership() {}

  public CoachTeamMembership(
      Coach coach, Team team, String role, LocalDate startDate, LocalDate endDate) {
    if (coach == null || team == null || startDate == null)
      throw new IllegalArgumentException("coach, team and startDate are required");
    if (endDate != null && endDate.isBefore(startDate))
      throw new IllegalArgumentException("endDate cannot be before startDate");
    if (role == null || role.isBlank()) throw new IllegalArgumentException("role is required");
    this.coach = coach;
    this.team = team;
    this.role = role.trim();
    this.startDate = startDate;
    this.endDate = endDate;
    this.current = endDate == null;
  }

  public Long getId() {
    return id;
  }

  public Coach getCoach() {
    return coach;
  }

  public Team getTeam() {
    return team;
  }

  public String getRole() {
    return role;
  }

  public LocalDate getStartDate() {
    return startDate;
  }

  public LocalDate getEndDate() {
    return endDate;
  }

  public boolean isCurrent() {
    return current;
  }
}
