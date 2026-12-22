package com.h2football.module.masterdata.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.persistence.*;

@Entity
@Table(
    name = "team_season_standings",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_team_season_standing_source",
            columnNames = {"season_id", "team_id", "provider", "table_type", "group_name"}),
    indexes = {
      @Index(
          name = "idx_team_season_standing_position",
          columnList = "season_id, provider, table_type, position"),
      @Index(name = "idx_team_season_standing_team", columnList = "team_id, season_id")
    })
public class TeamSeasonStanding extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "season_id", nullable = false)
  private Season season;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "team_id", nullable = false)
  private Team team;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private Provider provider;

  @Column(name = "table_type", nullable = false, length = 20)
  private String tableType;

  @Column(name = "group_name", nullable = false, length = 120)
  private String groupName;

  @Column(nullable = false)
  private Integer position;

  @Column(name = "matches_played")
  private Integer matchesPlayed;

  private Integer wins;
  private Integer draws;
  private Integer losses;

  @Column(name = "goals_for")
  private Integer goalsFor;

  @Column(name = "goals_against")
  private Integer goalsAgainst;

  @Column(name = "goal_difference")
  private Integer goalDifference;

  private Integer points;

  @Column(length = 160)
  private String promotion;

  protected TeamSeasonStanding() {}

  public TeamSeasonStanding(
      Season season,
      Team team,
      Provider provider,
      String tableType,
      String groupName,
      Integer position,
      Integer matchesPlayed,
      Integer wins,
      Integer draws,
      Integer losses,
      Integer goalsFor,
      Integer goalsAgainst,
      Integer points,
      String promotion) {
    apply(
        season,
        team,
        provider,
        tableType,
        groupName,
        position,
        matchesPlayed,
        wins,
        draws,
        losses,
        goalsFor,
        goalsAgainst,
        points,
        promotion);
  }

  public void apply(
      Season season,
      Team team,
      Provider provider,
      String tableType,
      String groupName,
      Integer position,
      Integer matchesPlayed,
      Integer wins,
      Integer draws,
      Integer losses,
      Integer goalsFor,
      Integer goalsAgainst,
      Integer points,
      String promotion) {
    if (season == null || team == null || provider == null) {
      throw new IllegalArgumentException("Season, team and provider are required");
    }
    this.season = season;
    this.team = team;
    this.provider = provider;
    this.tableType = required(tableType, "tableType", 20);
    this.groupName = required(groupName, "groupName", 120);
    if (position == null || position <= 0) {
      throw new IllegalArgumentException("position must be positive");
    }
    validateNonNegative(matchesPlayed, "matchesPlayed");
    validateNonNegative(wins, "wins");
    validateNonNegative(draws, "draws");
    validateNonNegative(losses, "losses");
    validateNonNegative(goalsFor, "goalsFor");
    validateNonNegative(goalsAgainst, "goalsAgainst");
    validateNonNegative(points, "points");
    this.position = position;
    this.matchesPlayed = matchesPlayed;
    this.wins = wins;
    this.draws = draws;
    this.losses = losses;
    this.goalsFor = goalsFor;
    this.goalsAgainst = goalsAgainst;
    this.goalDifference = goalsFor == null || goalsAgainst == null ? null : goalsFor - goalsAgainst;
    this.points = points;
    this.promotion =
        promotion == null || promotion.isBlank() ? null : required(promotion, "promotion", 160);
  }

  private static String required(String value, String field, int maxLength) {
    if (value == null || value.isBlank() || value.trim().length() > maxLength) {
      throw new IllegalArgumentException(field + " is invalid");
    }
    return value.trim();
  }

  private static void validateNonNegative(Integer value, String field) {
    if (value != null && value < 0) {
      throw new IllegalArgumentException(field + " must not be negative");
    }
  }

  public Long getId() {
    return id;
  }

  public Season getSeason() {
    return season;
  }

  public Team getTeam() {
    return team;
  }

  public Provider getProvider() {
    return provider;
  }

  public String getTableType() {
    return tableType;
  }

  public String getGroupName() {
    return groupName;
  }

  public Integer getPosition() {
    return position;
  }

  public Integer getMatchesPlayed() {
    return matchesPlayed;
  }

  public Integer getWins() {
    return wins;
  }

  public Integer getDraws() {
    return draws;
  }

  public Integer getLosses() {
    return losses;
  }

  public Integer getGoalsFor() {
    return goalsFor;
  }

  public Integer getGoalsAgainst() {
    return goalsAgainst;
  }

  public Integer getGoalDifference() {
    return goalDifference;
  }

  public Integer getPoints() {
    return points;
  }

  public String getPromotion() {
    return promotion;
  }
}
