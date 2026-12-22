package com.h2football.module.provider.sofascore.model;

import java.time.Instant;

public record SofaScoreEventSnapshot(
    String externalId,
    Instant kickoffAt,
    String homeTeamExternalId,
    String awayTeamExternalId,
    String statusCode,
    Integer providerStatusCode,
    String providerStatusDescription,
    Integer winnerCode,
    String customId,
    String slug,
    Integer round,
    Integer homeScore,
    Integer awayScore,
    Integer homeHalfTimeScore,
    Integer awayHalfTimeScore,
    Integer homeSecondHalfScore,
    Integer awaySecondHalfScore,
    Integer homeNormalTimeScore,
    Integer awayNormalTimeScore,
    Integer homeExtraTimeScore,
    Integer awayExtraTimeScore,
    Integer homePenaltyScore,
    Integer awayPenaltyScore,
    String venueName,
    String venueCity,
    String refereeName,
    Integer attendance,
    Boolean neutralVenue) {

  /** Backward-compatible constructor for callers that only provide the original match fields. */
  public SofaScoreEventSnapshot(
      String externalId, Instant kickoffAt, String homeTeamExternalId,
      String awayTeamExternalId, String statusCode, Integer homeScore, Integer awayScore,
      Integer homeHalfTimeScore, Integer awayHalfTimeScore,
      Integer homeExtraTimeScore, Integer awayExtraTimeScore,
      Integer homePenaltyScore, Integer awayPenaltyScore,
      String roundName, String stageName, String groupName,
      String venueName, String venueCity, String refereeName,
      Integer attendance, boolean neutralVenue) {
    this(externalId, kickoffAt, homeTeamExternalId, awayTeamExternalId, statusCode,
        null, null, null, null, null, null, homeScore, awayScore,
        homeHalfTimeScore, awayHalfTimeScore, null, null, null, null,
        homeExtraTimeScore, awayExtraTimeScore, homePenaltyScore, awayPenaltyScore,
        venueName, venueCity, refereeName, attendance, neutralVenue);
  }

  public SofaScoreEventSnapshot(String externalId, Instant kickoffAt,
      String homeTeamExternalId, String awayTeamExternalId, String statusCode,
      Integer homeScore, Integer awayScore, String ignoredRoundName) {
    this(externalId, kickoffAt, homeTeamExternalId, awayTeamExternalId, statusCode,
        null, null, null, null, null, null, homeScore, awayScore,
        null, null, null, null, null, null, null, null, null, null,
        null, null, null, null, null);
  }
}
