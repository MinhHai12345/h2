package com.h2football.module.provider.sofascore.model;

import java.time.Instant;

public record SofaScoreEventSnapshot(
    String externalId,
    Instant kickoffAt,
    String homeTeamExternalId,
    String awayTeamExternalId,
    String statusCode,
    Integer homeScore,
    Integer awayScore,
    Integer homeHalfTimeScore,
    Integer awayHalfTimeScore,
    Integer homeExtraTimeScore,
    Integer awayExtraTimeScore,
    Integer homePenaltyScore,
    Integer awayPenaltyScore,
    String roundName,
    String stageName,
    String groupName,
    String venueName,
    String venueCity,
    String refereeName,
    Integer attendance,
    boolean neutralVenue) {
  public SofaScoreEventSnapshot(String externalId, Instant kickoffAt,
      String homeTeamExternalId, String awayTeamExternalId, String statusCode,
      Integer homeScore, Integer awayScore, String roundName) {
    this(externalId, kickoffAt, homeTeamExternalId, awayTeamExternalId, statusCode,
        homeScore, awayScore, null, null, null, null, null, null, roundName,
        null, null, null, null, null, null, false);
  }
}
