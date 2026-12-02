package com.h2football.module.provider.sofascore.mapper;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import com.h2football.module.provider.sofascore.model.SofaScoreEventSnapshot;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class SofaScoreMatchMapper {
  public SofaScoreEventSnapshot toSnapshot(SofaScoreDtos.Event event) {
    if (event == null || event.id() == null || event.startTimestamp() == null
        || event.homeTeam() == null || event.homeTeam().id() == null
        || event.awayTeam() == null || event.awayTeam().id() == null) {
      return null;
    }
    SofaScoreDtos.Score home = event.homeScore();
    SofaScoreDtos.Score away = event.awayScore();
    SofaScoreDtos.Venue venue = event.venue();
    String venueCity = venue == null || venue.city() == null ? null : venue.city().name();
    String referee = event.referee() == null ? null : event.referee().name();
    String stage = event.tournamentRound() == null ? null : event.tournamentRound().name();
    String group = event.tournamentRound() == null ? null : event.tournamentRound().slug();
    return new SofaScoreEventSnapshot(
        event.id().toString(),
        Instant.ofEpochSecond(event.startTimestamp()),
        event.homeTeam().id().toString(),
        event.awayTeam().id().toString(),
        event.status() == null ? null : event.status().type(),
        score(home, true),
        score(away, true),
        score(home, false),
        score(away, false),
        home == null ? null : home.overtime(),
        away == null ? null : away.overtime(),
        home == null ? null : home.penalties(),
        away == null ? null : away.penalties(),
        event.roundInfo() == null ? null : event.roundInfo().name(),
        stage,
        group,
        venue == null ? null : venue.name(),
        venueCity,
        referee,
        event.attendance(),
        Boolean.TRUE.equals(event.neutralGround()));
  }

  private Integer score(SofaScoreDtos.Score score, boolean current) {
    if (score == null) return null;
    if (current) return score.current() != null ? score.current() : score.display();
    if (score.period1() != null) return score.period1();
    return score.normaltime() == null ? null : score.normaltime();
  }
}
