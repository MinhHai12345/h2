package com.h2football.module.match.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.competition.domain.model.CompetitionGroup;
import com.h2football.module.competition.domain.model.CompetitionRound;
import com.h2football.module.competition.domain.model.CompetitionStage;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "matches", indexes = {
    @Index(name = "idx_matches_season_kickoff", columnList = "season_id, kickoff_at"),
    @Index(name = "idx_matches_home_kickoff", columnList = "home_team_id, kickoff_at"),
    @Index(name = "idx_matches_away_kickoff", columnList = "away_team_id, kickoff_at")
})
public class Match extends AuditableEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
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
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "competition_stage_id")
  private CompetitionStage competitionStage;
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "competition_round_id")
  private CompetitionRound competitionRound;
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "competition_group_id")
  private CompetitionGroup competitionGroup;
  @Column(name = "kickoff_at", nullable = false)
  private Instant kickoffAt;
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private MatchStatus status;
  @Column(name = "home_score")
  private Integer homeScore;
  @Column(name = "away_score")
  private Integer awayScore;
  @Column(name = "round_name", length = 80)
  private String roundName;

  protected Match() {}

  public Match(Season season, Team homeTeam, Team awayTeam, Instant kickoffAt, MatchStatus status,
      Integer homeScore, Integer awayScore, String roundName) {
    if (season == null || homeTeam == null || awayTeam == null || kickoffAt == null || status == null)
      throw new IllegalArgumentException("Season, teams, kickoffAt and status are required");
    if (homeTeam == awayTeam || (homeTeam.getId() != null && homeTeam.getId().equals(awayTeam.getId())))
      throw new IllegalArgumentException("Home team and away team must be different");
    validateScores(homeScore, awayScore);
    this.season = season; this.homeTeam = homeTeam; this.awayTeam = awayTeam;
    this.kickoffAt = kickoffAt; this.status = status;
    this.homeScore = homeScore; this.awayScore = awayScore;
    this.roundName = normalizeRoundName(roundName);
  }

  public void assignCompetitionStructure(CompetitionStage stage, CompetitionRound round,
      CompetitionGroup group) {
    if (stage != null && !sameSeason(stage.getSeason(), season))
      throw new IllegalArgumentException("Competition stage must belong to the match season");
    if (round != null && (stage == null || !sameEntity(round.getStage(), stage)))
      throw new IllegalArgumentException("Competition round must belong to the selected stage");
    if (group != null && (stage == null || !sameEntity(group.getStage(), stage)))
      throw new IllegalArgumentException("Competition group must belong to the selected stage");
    this.competitionStage = stage; this.competitionRound = round; this.competitionGroup = group;
  }

  public void updateSnapshot(Instant kickoffAt, MatchStatus status, Integer homeScore,
      Integer awayScore, String roundName) {
    if (kickoffAt == null || status == null)
      throw new IllegalArgumentException("kickoffAt and status are required");
    validateScores(homeScore, awayScore);
    this.kickoffAt = kickoffAt; this.status = status;
    if (homeScore != null) this.homeScore = homeScore;
    if (awayScore != null) this.awayScore = awayScore;
    this.roundName = normalizeRoundName(roundName);
  }
  private static boolean sameSeason(Season a, Season b) {
    return a == b || (a != null && b != null && a.getId() != null && a.getId().equals(b.getId()));
  }
  private static boolean sameEntity(Object a, Object b) {
    if (a == b) return true;
    if (a == null || b == null) return false;
    try {
      Long idA = (Long) a.getClass().getMethod("getId").invoke(a);
      Long idB = (Long) b.getClass().getMethod("getId").invoke(b);
      return idA != null && idA.equals(idB);
    } catch (ReflectiveOperationException ex) { return false; }
  }
  private static void validateScores(Integer home, Integer away) {
    if ((home != null && home < 0) || (away != null && away < 0))
      throw new IllegalArgumentException("Scores cannot be negative");
  }
  private static String normalizeRoundName(String value) {
    if (value == null || value.isBlank()) return null;
    String result = value.trim();
    if (result.length() > 80) throw new IllegalArgumentException("roundName exceeds 80 characters");
    return result;
  }
  public Long getId() { return id; }
  public Season getSeason() { return season; }
  public Team getHomeTeam() { return homeTeam; }
  public Team getAwayTeam() { return awayTeam; }
  public CompetitionStage getCompetitionStage() { return competitionStage; }
  public CompetitionRound getCompetitionRound() { return competitionRound; }
  public CompetitionGroup getCompetitionGroup() { return competitionGroup; }
  public Instant getKickoffAt() { return kickoffAt; }
  public MatchStatus getStatus() { return status; }
  public Integer getHomeScore() { return homeScore; }
  public Integer getAwayScore() { return awayScore; }
  public String getRoundName() { return roundName; }
}
