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
    name = "team_seasons",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_team_seasons_team_season",
            columnNames = {"team_id", "season_id"}))
public class TeamSeason extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "team_id", nullable = false)
  private Team team;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "season_id", nullable = false)
  private Season season;

  @Column(name = "participation_status", nullable = false, length = 20)
  private String participationStatus = "ACTIVE";

  @Column(name = "joined_at")
  private LocalDate joinedAt;

  @Column(name = "left_at")
  private LocalDate leftAt;

  protected TeamSeason() {}

  public TeamSeason(Team team, Season season, LocalDate joinedAt) {
    if (team == null || season == null)
      throw new IllegalArgumentException("team and season are required");
    this.team = team;
    this.season = season;
    this.joinedAt = joinedAt;
  }

  public void updateParticipation(String status, LocalDate joinedAt, LocalDate leftAt) {
    if (status != null && !status.isBlank()) {
      String normalized = status.trim().toUpperCase();
      if (!java.util.Set.of("ACTIVE", "WITHDRAWN", "COMPLETED").contains(normalized))
        throw new IllegalArgumentException("Unsupported participation status: " + status);
      this.participationStatus = normalized;
    }
    if (joinedAt != null) this.joinedAt = joinedAt;
    if (leftAt != null) {
      if (joinedAt != null && leftAt.isBefore(joinedAt))
        throw new IllegalArgumentException("leftAt cannot be before joinedAt");
      this.leftAt = leftAt;
    }
  }

  public Long getId() {
    return id;
  }

  public Team getTeam() {
    return team;
  }

  public Season getSeason() {
    return season;
  }

  public String getParticipationStatus() {
    return participationStatus;
  }

  public LocalDate getJoinedAt() {
    return joinedAt;
  }

  public LocalDate getLeftAt() {
    return leftAt;
  }
}
