package com.h2football.module.match.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "match_periods", uniqueConstraints = @UniqueConstraint(
    name = "uk_match_period_code", columnNames = {"match_id", "period_code"}))
public class MatchPeriod extends AuditableEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "match_id", nullable = false)
  private Match match;
  @Column(name = "period_code", nullable = false, length = 30)
  private String code;
  @Column(nullable = false, length = 80)
  private String name;
  @Column(name = "period_order", nullable = false)
  private int order;
  @Column(name = "home_score")
  private Integer homeScore;
  @Column(name = "away_score")
  private Integer awayScore;
  @Column(name = "start_minute")
  private Integer startMinute;
  @Column(name = "end_minute")
  private Integer endMinute;

  protected MatchPeriod() {}
  public MatchPeriod(Match match, String code, String name, int order, Integer homeScore,
      Integer awayScore, Integer startMinute, Integer endMinute) {
    if (match == null || code == null || code.isBlank() || name == null || name.isBlank())
      throw new IllegalArgumentException("match, code and name are required");
    if (order < 1 || invalidScore(homeScore) || invalidScore(awayScore)
        || (startMinute != null && startMinute < 0) || (endMinute != null && endMinute < 0)
        || (startMinute != null && endMinute != null && endMinute < startMinute))
      throw new IllegalArgumentException("Invalid period order, score or minute range");
    this.match = match; this.code = code.trim(); this.name = name.trim(); this.order = order;
    this.homeScore = homeScore; this.awayScore = awayScore;
    this.startMinute = startMinute; this.endMinute = endMinute;
  }
  private static boolean invalidScore(Integer value) { return value != null && value < 0; }
  public Long getId() { return id; }
  public Match getMatch() { return match; }
  public String getCode() { return code; }
  public String getName() { return name; }
  public int getOrder() { return order; }
  public Integer getHomeScore() { return homeScore; }
  public Integer getAwayScore() { return awayScore; }
  public Integer getStartMinute() { return startMinute; }
  public Integer getEndMinute() { return endMinute; }
}
