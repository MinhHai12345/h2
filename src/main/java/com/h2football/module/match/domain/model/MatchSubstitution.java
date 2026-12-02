package com.h2football.module.match.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.player.domain.model.Player;
import jakarta.persistence.*;

@Entity
@Table(name = "match_substitutions", uniqueConstraints = @UniqueConstraint(
    name = "uk_match_substitution_source", columnNames = {"match_id", "provider", "external_id"}))
public class MatchSubstitution extends AuditableEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "match_id", nullable = false)
  private Match match;
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "team_id", nullable = false)
  private Team team;
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "player_in_id", nullable = false)
  private Player playerIn;
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "player_out_id", nullable = false)
  private Player playerOut;
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private com.h2football.module.identity.domain.model.Provider provider;
  @Column(name = "external_id", nullable = false, length = 120)
  private String externalId;
  @Column(nullable = false)
  private int minute;
  @Column(name = "added_time")
  private Integer addedTime;

  protected MatchSubstitution() {}
  public MatchSubstitution(Match match, Team team, Player playerIn, Player playerOut,
      com.h2football.module.identity.domain.model.Provider provider, String externalId,
      int minute, Integer addedTime) {
    if (match == null || team == null || playerIn == null || playerOut == null || provider == null
        || externalId == null || externalId.isBlank())
      throw new IllegalArgumentException("Match, team, players, provider and externalId are required");
    if (minute < 0 || (addedTime != null && addedTime < 0)
        || (playerIn == playerOut)
        || (playerIn.getId() != null && playerIn.getId().equals(playerOut.getId()))) {
      throw new IllegalArgumentException("Invalid substitution minute or players");
    }
    if (!isParticipant(team, match.getHomeTeam()) && !isParticipant(team, match.getAwayTeam())) {
      throw new IllegalArgumentException("Substitution team must participate in the match");
    }
    this.match = match; this.team = team; this.playerIn = playerIn; this.playerOut = playerOut;
    this.provider = provider; this.externalId = externalId.trim(); this.minute = minute; this.addedTime = addedTime;
  }
  private static boolean isParticipant(Team candidate, Team participant) {
    return candidate == participant
        || (candidate.getId() != null && candidate.getId().equals(participant.getId()));
  }

  public Long getId() { return id; }
  public Match getMatch() { return match; }
  public Team getTeam() { return team; }
  public Player getPlayerIn() { return playerIn; }
  public Player getPlayerOut() { return playerOut; }
  public int getMinute() { return minute; }
  public Integer getAddedTime() { return addedTime; }
}
