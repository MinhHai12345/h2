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

  @Column(name = "provider_status_code")
  private Integer providerStatusCode;

  @Column(name = "provider_status_description", length = 80)
  private String providerStatusDescription;

  @Column(name = "winner_code")
  private Integer winnerCode;

  @Column(name = "provider_custom_id", length = 80)
  private String providerCustomId;

  @Column(name = "slug", length = 180)
  private String slug;

  @Column(name = "round_number")
  private Integer round;

  @Column(name = "home_score")
  private Integer homeScore;

  @Column(name = "away_score")
  private Integer awayScore;

  @Column(name = "home_half_time_score")
  private Integer homeHalfTimeScore;

  @Column(name = "away_half_time_score")
  private Integer awayHalfTimeScore;

  @Column(name = "home_second_half_score")
  private Integer homeSecondHalfScore;

  @Column(name = "away_second_half_score")
  private Integer awaySecondHalfScore;

  @Column(name = "home_normal_time_score")
  private Integer homeNormalTimeScore;

  @Column(name = "away_normal_time_score")
  private Integer awayNormalTimeScore;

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

  @Column(name = "neutral_venue")
  private Boolean neutralVenue;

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
    this(season, homeTeam, awayTeam, kickoffAt, status, null, null, null, null, null,
        null, null, null, homeScore, awayScore, homeHalfTimeScore, awayHalfTimeScore,
        null, null, null, null, homeExtraTimeScore, awayExtraTimeScore,
        homePenaltyScore, awayPenaltyScore, null, null, null, roundName,
        stageName, groupName, venueName, venueCity, refereeName, attendance, neutralVenue);
  }

  public Match(Season season, Team homeTeam, Team awayTeam, Instant kickoffAt,
      MatchStatus status, Integer providerStatusCode, String providerStatusDescription,
      Integer winnerCode, String providerCustomId, String slug, Integer round,
      Integer homeScore, Integer awayScore, Integer homeHalfTimeScore, Integer awayHalfTimeScore,
      Integer homeSecondHalfScore, Integer awaySecondHalfScore,
      Integer homeNormalTimeScore, Integer awayNormalTimeScore,
      Integer homeExtraTimeScore, Integer awayExtraTimeScore,
      Integer homePenaltyScore, Integer awayPenaltyScore,
      String venueName, String venueCity, String refereeName,
      Integer attendance, Boolean neutralVenue) {
    if (season == null || homeTeam == null || awayTeam == null || kickoffAt == null || status == null) {
      throw new IllegalArgumentException("Season, teams, kickoffAt and status are required");
    }
    if (homeTeam.getId() != null && homeTeam.getId().equals(awayTeam.getId())) {
      throw new IllegalArgumentException("Home team and away team must be different");
    }
    this.season = season;
    this.homeTeam = homeTeam;
    this.awayTeam = awayTeam;
    updateSnapshot(kickoffAt, status, providerStatusCode, providerStatusDescription,
        winnerCode, providerCustomId, slug, round, homeScore, awayScore,
        homeHalfTimeScore, awayHalfTimeScore, homeSecondHalfScore, awaySecondHalfScore,
        homeNormalTimeScore, awayNormalTimeScore, homeExtraTimeScore, awayExtraTimeScore,
        homePenaltyScore, awayPenaltyScore, venueName, venueCity, refereeName, attendance,
        neutralVenue);
  }

  public void updateSnapshot(Instant kickoffAt, MatchStatus status,
      Integer providerStatusCode, String providerStatusDescription, Integer winnerCode,
      String providerCustomId, String slug, Integer round,
      Integer homeScore, Integer awayScore, Integer homeHalfTimeScore, Integer awayHalfTimeScore,
      Integer homeSecondHalfScore, Integer awaySecondHalfScore,
      Integer homeNormalTimeScore, Integer awayNormalTimeScore,
      Integer homeExtraTimeScore, Integer awayExtraTimeScore,
      Integer homePenaltyScore, Integer awayPenaltyScore,
      String venueName, String venueCity, String refereeName, Integer attendance,
      Boolean neutralVenue) {
    if (kickoffAt == null || status == null) {
      throw new IllegalArgumentException("kickoffAt and status are required");
    }
    validateScore(homeScore, "homeScore");
    validateScore(awayScore, "awayScore");
    validateScore(homeHalfTimeScore, "homeHalfTimeScore");
    validateScore(awayHalfTimeScore, "awayHalfTimeScore");
    validateScore(homeSecondHalfScore, "homeSecondHalfScore");
    validateScore(awaySecondHalfScore, "awaySecondHalfScore");
    validateScore(homeNormalTimeScore, "homeNormalTimeScore");
    validateScore(awayNormalTimeScore, "awayNormalTimeScore");
    validateScore(homeExtraTimeScore, "homeExtraTimeScore");
    validateScore(awayExtraTimeScore, "awayExtraTimeScore");
    validateScore(homePenaltyScore, "homePenaltyScore");
    validateScore(awayPenaltyScore, "awayPenaltyScore");
    if (round != null && round < 0) throw new IllegalArgumentException("round must not be negative");
    if (winnerCode != null && (winnerCode < 0 || winnerCode > 3)) {
      throw new IllegalArgumentException("winnerCode must be between 0 and 3");
    }
    if (attendance != null && attendance < 0) {
      throw new IllegalArgumentException("attendance must not be negative");
    }

    this.kickoffAt = kickoffAt;
    if (status != MatchStatus.UNKNOWN || this.status == null) this.status = status;
    if (providerStatusCode != null) this.providerStatusCode = providerStatusCode;
    this.providerStatusDescription = preferIncoming(providerStatusDescription, this.providerStatusDescription, 80);
    if (winnerCode != null) this.winnerCode = winnerCode;
    this.providerCustomId = preferIncoming(providerCustomId, this.providerCustomId, 80);
    this.slug = preferIncoming(slug, this.slug, 180);
    if (round != null) this.round = round;
    if (homeScore != null) this.homeScore = homeScore;
    if (awayScore != null) this.awayScore = awayScore;
    if (homeHalfTimeScore != null) this.homeHalfTimeScore = homeHalfTimeScore;
    if (awayHalfTimeScore != null) this.awayHalfTimeScore = awayHalfTimeScore;
    if (homeSecondHalfScore != null) this.homeSecondHalfScore = homeSecondHalfScore;
    if (awaySecondHalfScore != null) this.awaySecondHalfScore = awaySecondHalfScore;
    if (homeNormalTimeScore != null) this.homeNormalTimeScore = homeNormalTimeScore;
    if (awayNormalTimeScore != null) this.awayNormalTimeScore = awayNormalTimeScore;
    if (homeExtraTimeScore != null) this.homeExtraTimeScore = homeExtraTimeScore;
    if (awayExtraTimeScore != null) this.awayExtraTimeScore = awayExtraTimeScore;
    if (homePenaltyScore != null) this.homePenaltyScore = homePenaltyScore;
    if (awayPenaltyScore != null) this.awayPenaltyScore = awayPenaltyScore;
    this.venueName = preferIncoming(venueName, this.venueName, 160);
    this.venueCity = preferIncoming(venueCity, this.venueCity, 120);
    this.refereeName = preferIncoming(refereeName, this.refereeName, 160);
    if (attendance != null) this.attendance = attendance;
    if (neutralVenue != null) this.neutralVenue = neutralVenue;
  }

  private static Integer validateScore(Integer value, String field) {
    if (value != null && value < 0) throw new IllegalArgumentException(field + " must not be negative");
    return value;
  }

  private static String preferIncoming(String incoming, String existing, int maxLength) {
    if (incoming == null || incoming.isBlank()) return existing;
    String normalized = incoming.trim();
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
  public Integer getProviderStatusCode() { return providerStatusCode; }
  public String getProviderStatusDescription() { return providerStatusDescription; }
  public Integer getWinnerCode() { return winnerCode; }
  public String getProviderCustomId() { return providerCustomId; }
  public String getSlug() { return slug; }
  public Integer getRound() { return round; }
  public Integer getHomeScore() { return homeScore; }
  public Integer getAwayScore() { return awayScore; }
  public Integer getHomeHalfTimeScore() { return homeHalfTimeScore; }
  public Integer getAwayHalfTimeScore() { return awayHalfTimeScore; }
  public Integer getHomeSecondHalfScore() { return homeSecondHalfScore; }
  public Integer getAwaySecondHalfScore() { return awaySecondHalfScore; }
  public Integer getHomeNormalTimeScore() { return homeNormalTimeScore; }
  public Integer getAwayNormalTimeScore() { return awayNormalTimeScore; }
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
  public Boolean getNeutralVenue() { return neutralVenue; }
  public boolean isNeutralVenue() { return Boolean.TRUE.equals(neutralVenue); }
}
