package com.h2football.module.match.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "matches")
public class Match extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "season_id", nullable = false)
  private Season season;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "home_team_id", nullable = false)
  private Team homeTeam;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "away_team_id", nullable = false)
  private Team awayTeam;

  @Column(name = "kickoff_at", nullable = false)
  private Instant kickoffAt;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private MatchStatus status;

  @Column(name = "home_score")
  private Integer homeScore;

  @Column(name = "away_score")
  private Integer awayScore;

  @Column(name = "home_half_time_score")
  private Integer homeHalfTimeScore;

  @Column(name = "away_half_time_score")
  private Integer awayHalfTimeScore;

  @Column(name = "home_extra_time_score")
  private Integer homeExtraTimeScore;

  @Column(name = "away_extra_time_score")
  private Integer awayExtraTimeScore;

  @Column(name = "home_penalty_score")
  private Integer homePenaltyScore;

  @Column(name = "away_penalty_score")
  private Integer awayPenaltyScore;

  @Column(name = "round_name", length = 100)
  private String roundName;

  @Column(name = "stage_name", length = 100)
  private String stageName;

  @Column(name = "group_name", length = 100)
  private String groupName;

  @Column(name = "venue_name", length = 160)
  private String venueName;

  @Column(name = "venue_city", length = 120)
  private String venueCity;

  @Column(name = "referee_name", length = 160)
  private String refereeName;

  @Column(name = "attendance")
  private Integer attendance;

  @Column(name = "neutral_venue", nullable = false)
  private boolean neutralVenue;

  protected Match() {}

  public Match(Season season, Team homeTeam, Team awayTeam, Instant kickoffAt,
      MatchStatus status, Integer homeScore, Integer awayScore, String roundName) {
    this(season, homeTeam, awayTeam, kickoffAt, status, homeScore, awayScore,
        null, null, null, null, null, null, roundName, null, null, null, null, null, null, false);
  }

  public Match(Season season, Team homeTeam, Team awayTeam, Instant kickoffAt,
      MatchStatus status, Integer homeScore, Integer awayScore,
      Integer homeHalfTimeScore, Integer awayHalfTimeScore,
      Integer homeExtraTimeScore, Integer awayExtraTimeScore,
      Integer homePenaltyScore, Integer awayPenaltyScore,
      String roundName, String stageName, String groupName,
      String venueName, String venueCity, String refereeName,
      Integer attendance, boolean neutralVenue) {
    if (season == null || homeTeam == null || awayTeam == null || kickoffAt == null || status == null) {
      throw new IllegalArgumentException("Season, teams, kickoffAt and status are required");
    }
    if (homeTeam.getId() != null && homeTeam.getId().equals(awayTeam.getId())) {
      throw new IllegalArgumentException("Home team and away team must be different");
    }
    this.season = season;
    this.homeTeam = homeTeam;
    this.awayTeam = awayTeam;
    updateSnapshot(kickoffAt, status, homeScore, awayScore, homeHalfTimeScore,
        awayHalfTimeScore, homeExtraTimeScore, awayExtraTimeScore, homePenaltyScore,
        awayPenaltyScore, roundName, stageName, groupName, venueName, venueCity,
        refereeName, attendance, neutralVenue);
  }

  public void updateSnapshot(Instant kickoffAt, MatchStatus status,
      Integer homeScore, Integer awayScore, String roundName) {
    updateSnapshot(kickoffAt, status, homeScore, awayScore, homeHalfTimeScore,
        awayHalfTimeScore, homeExtraTimeScore, awayExtraTimeScore, homePenaltyScore,
        awayPenaltyScore, roundName, stageName, groupName, venueName, venueCity,
        refereeName, attendance, neutralVenue);
  }

  public void updateSnapshot(Instant kickoffAt, MatchStatus status,
      Integer homeScore, Integer awayScore,
      Integer homeHalfTimeScore, Integer awayHalfTimeScore,
      Integer homeExtraTimeScore, Integer awayExtraTimeScore,
      Integer homePenaltyScore, Integer awayPenaltyScore,
      String roundName, String stageName, String groupName,
      String venueName, String venueCity, String refereeName,
      Integer attendance, boolean neutralVenue) {
    if (kickoffAt == null || status == null) {
      throw new IllegalArgumentException("kickoffAt and status are required");
    }
    validateScore(homeScore, "homeScore");
    validateScore(awayScore, "awayScore");
    validateScore(homeHalfTimeScore, "homeHalfTimeScore");
    validateScore(awayHalfTimeScore, "awayHalfTimeScore");
    validateScore(homeExtraTimeScore, "homeExtraTimeScore");
    validateScore(awayExtraTimeScore, "awayExtraTimeScore");
    validateScore(homePenaltyScore, "homePenaltyScore");
    validateScore(awayPenaltyScore, "awayPenaltyScore");
    if (attendance != null && attendance < 0) {
      throw new IllegalArgumentException("attendance must not be negative");
    }
    this.kickoffAt = kickoffAt;
    this.status = status;
    this.homeScore = homeScore;
    this.awayScore = awayScore;
    this.homeHalfTimeScore = homeHalfTimeScore;
    this.awayHalfTimeScore = awayHalfTimeScore;
    this.homeExtraTimeScore = homeExtraTimeScore;
    this.awayExtraTimeScore = awayExtraTimeScore;
    this.homePenaltyScore = homePenaltyScore;
    this.awayPenaltyScore = awayPenaltyScore;
    this.roundName = normalize(roundName, 100);
    this.stageName = normalize(stageName, 100);
    this.groupName = normalize(groupName, 100);
    this.venueName = normalize(venueName, 160);
    this.venueCity = normalize(venueCity, 120);
    this.refereeName = normalize(refereeName, 160);
    this.attendance = attendance;
    this.neutralVenue = neutralVenue;
  }

  private static void validateScore(Integer value, String field) {
    if (value != null && value < 0) {
      throw new IllegalArgumentException(field + " must not be negative");
    }
  }

  private static String normalize(String value, int maxLength) {
    if (value == null || value.isBlank()) return null;
    String normalized = value.trim();
    if (normalized.length() > maxLength) {
      throw new IllegalArgumentException("Match text exceeds " + maxLength + " characters");
    }
    return normalized;
  }

  public Long getId() { return id; }
  public Season getSeason() { return season; }
  public Team getHomeTeam() { return homeTeam; }
  public Team getAwayTeam() { return awayTeam; }
  public Instant getKickoffAt() { return kickoffAt; }
  public MatchStatus getStatus() { return status; }
  public Integer getHomeScore() { return homeScore; }
  public Integer getAwayScore() { return awayScore; }
  public Integer getHomeHalfTimeScore() { return homeHalfTimeScore; }
  public Integer getAwayHalfTimeScore() { return awayHalfTimeScore; }
  public Integer getHomeExtraTimeScore() { return homeExtraTimeScore; }
  public Integer getAwayExtraTimeScore() { return awayExtraTimeScore; }
  public Integer getHomePenaltyScore() { return homePenaltyScore; }
  public Integer getAwayPenaltyScore() { return awayPenaltyScore; }
  public String getRoundName() { return roundName; }
  public String getStageName() { return stageName; }
  public String getGroupName() { return groupName; }
  public String getVenueName() { return venueName; }
  public String getVenueCity() { return venueCity; }
  public String getRefereeName() { return refereeName; }
  public Integer getAttendance() { return attendance; }
  public boolean isNeutralVenue() { return neutralVenue; }
}
