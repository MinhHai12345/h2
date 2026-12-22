package com.h2football.module.provider.sofascore.mapper;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import com.h2football.module.provider.sofascore.model.SofaScoreEventSnapshot;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class SofaScoreMatchMapper {
  public SofaScoreEventSnapshot toSnapshot(SofaScoreDtos.Event event) {
    return toSnapshot(event, null);
  }

  public SofaScoreEventSnapshot toSnapshot(SofaScoreDtos.Event event, Integer fallbackRound) {
    if (event == null
        || event.id() == null
        || event.startTimestamp() == null
        || event.homeTeam() == null
        || event.homeTeam().id() == null
        || event.awayTeam() == null
        || event.awayTeam().id() == null) {
      return null;
    }

    SofaScoreDtos.Score home = event.homeScore();
    SofaScoreDtos.Score away = event.awayScore();
    SofaScoreDtos.Venue venue = event.venue();
    Integer round = event.roundInfo() == null ? null : event.roundInfo().round();
    if (round == null && event.tournamentRound() != null) {
      round = event.tournamentRound().round();
    }
    if (round == null) {
      round = fallbackRound;
    }

    return new SofaScoreEventSnapshot(
        event.id().toString(),
        Instant.ofEpochSecond(event.startTimestamp()),
        event.homeTeam().id().toString(),
        event.awayTeam().id().toString(),
        event.status() == null ? null : event.status().type(),
        event.status() == null ? null : event.status().code(),
        event.status() == null ? null : event.status().description(),
        event.winnerCode(),
        event.customId(),
        event.slug(),
        round,
        currentScore(home),
        currentScore(away),
        periodScore(home, true),
        periodScore(away, true),
        periodScore(home, false),
        periodScore(away, false),
        normalTimeScore(home),
        normalTimeScore(away),
        home == null ? null : home.overtime(),
        away == null ? null : away.overtime(),
        home == null ? null : home.penalties(),
        away == null ? null : away.penalties(),
        venue == null ? null : venue.name(),
        venue == null || venue.city() == null ? null : venue.city().name(),
        event.referee() == null ? null : event.referee().name(),
        event.attendance(),
        event.neutralGround());
  }

  private Integer currentScore(SofaScoreDtos.Score score) {
    if (score == null) return null;
    return score.current() != null ? score.current() : score.display();
  }

  private Integer periodScore(SofaScoreDtos.Score score, boolean firstHalf) {
    if (score == null) return null;
    return firstHalf ? score.period1() : score.period2();
  }

  private Integer normalTimeScore(SofaScoreDtos.Score score) {
    return score == null ? null : score.normaltime();
  }
}
