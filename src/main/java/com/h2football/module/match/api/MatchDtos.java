package com.h2football.module.match.api;

import com.h2football.module.match.domain.model.Match;
import com.h2football.module.match.domain.model.MatchStatus;
import java.time.Instant;

public final class MatchDtos {
  private MatchDtos() {}

  public record MatchResponse(
      Long id,
      Long seasonId,
      String seasonName,
      String leagueName,
      Long homeTeamId,
      String homeTeamName,
      Long awayTeamId,
      String awayTeamName,
      Instant kickoffAt,
      MatchStatus status,
      Integer providerStatusCode,
      String providerStatusDescription,
      Integer winnerCode,
      String providerCustomId,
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
    public static MatchResponse from(Match match) {
      return new MatchResponse(
          match.getId(),
          match.getSeason().getId(),
          match.getSeason().getDisplayName(),
          match.getSeason().getLeague().getName(),
          match.getHomeTeam().getId(),
          match.getHomeTeam().getName(),
          match.getAwayTeam().getId(),
          match.getAwayTeam().getName(),
          match.getKickoffAt(),
          match.getStatus(),
          match.getProviderStatusCode(),
          match.getProviderStatusDescription(),
          match.getWinnerCode(),
          match.getProviderCustomId(),
          match.getSlug(),
          match.getRound(),
          match.getHomeScore(),
          match.getAwayScore(),
          match.getHomeHalfTimeScore(),
          match.getAwayHalfTimeScore(),
          match.getHomeSecondHalfScore(),
          match.getAwaySecondHalfScore(),
          match.getHomeNormalTimeScore(),
          match.getAwayNormalTimeScore(),
          match.getHomeExtraTimeScore(),
          match.getAwayExtraTimeScore(),
          match.getHomePenaltyScore(),
          match.getAwayPenaltyScore(),
          match.getVenueName(),
          match.getVenueCity(),
          match.getRefereeName(),
          match.getAttendance(),
          match.getNeutralVenue());
    }
  }
}
