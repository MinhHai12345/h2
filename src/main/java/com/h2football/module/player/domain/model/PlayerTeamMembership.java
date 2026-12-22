package com.h2football.module.player.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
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
import java.util.Locale;
import java.util.Set;

@Entity
@Table(
    name = "player_team_memberships",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_player_team_membership_start",
            columnNames = {"player_id", "team_id", "season_id", "start_date"}))
public class PlayerTeamMembership extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "player_id", nullable = false)
  private Player player;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "team_id", nullable = false)
  private Team team;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "season_id")
  private Season season;

  @Column(name = "shirt_number")
  private Integer shirtNumber;

  @Column(length = 40)
  private String position;

  @Column(name = "membership_type", nullable = false, length = 20)
  private String membershipType = "PERMANENT";

  @Column(name = "start_date", nullable = false)
  private LocalDate startDate;

  @Column(name = "end_date")
  private LocalDate endDate;

  @Column(name = "is_current", nullable = false)
  private boolean current = true;

  protected PlayerTeamMembership() {}

  public PlayerTeamMembership(
      Player player,
      Team team,
      Season season,
      Integer shirtNumber,
      String position,
      String membershipType,
      LocalDate startDate,
      LocalDate endDate) {
    if (player == null || team == null || startDate == null)
      throw new IllegalArgumentException("player, team and startDate are required");
    if (endDate != null && endDate.isBefore(startDate))
      throw new IllegalArgumentException("endDate cannot be before startDate");
    validateShirtNumber(shirtNumber);
    this.player = player;
    this.team = team;
    this.season = season;
    this.shirtNumber = shirtNumber;
    this.position = clean(position, 40);
    this.membershipType =
        membershipType == null ? "PERMANENT" : membershipType.trim().toUpperCase(Locale.ROOT);
    if (!Set.of("PERMANENT", "LOAN", "ACADEMY").contains(this.membershipType))
      throw new IllegalArgumentException("Unsupported membership type: " + membershipType);
    this.startDate = startDate;
    this.endDate = endDate;
    this.current = endDate == null;
  }

  public void updateRosterSnapshot(Integer shirtNumber, String position) {
    validateShirtNumber(shirtNumber);
    if (shirtNumber != null) this.shirtNumber = shirtNumber;
    String normalizedPosition = clean(position, 40);
    if (normalizedPosition != null) this.position = normalizedPosition;
  }

  public void close(LocalDate endDate) {
    if (endDate == null) throw new IllegalArgumentException("endDate is required");
    if (!current) return;
    this.endDate = endDate.isBefore(startDate) ? startDate : endDate;
    this.current = false;
  }

  private static void validateShirtNumber(Integer shirtNumber) {
    if (shirtNumber != null && (shirtNumber < 1 || shirtNumber > 99))
      throw new IllegalArgumentException("shirtNumber must be between 1 and 99");
  }

  private static String clean(String value, int max) {
    if (value == null || value.isBlank()) return null;
    String result = value.trim();
    if (result.length() > max) throw new IllegalArgumentException("Position is too long");
    return result;
  }

  public Long getId() {
    return id;
  }

  public Player getPlayer() {
    return player;
  }

  public Team getTeam() {
    return team;
  }

  public Season getSeason() {
    return season;
  }

  public Integer getShirtNumber() {
    return shirtNumber;
  }

  public String getPosition() {
    return position;
  }

  public String getMembershipType() {
    return membershipType;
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
