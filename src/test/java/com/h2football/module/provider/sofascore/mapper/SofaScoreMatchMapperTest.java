package com.h2football.module.provider.sofascore.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class SofaScoreMatchMapperTest {
  private final SofaScoreMatchMapper mapper = new SofaScoreMatchMapper();

  @Test
  void mapsFinishedEventAndCurrentScore() {
    SofaScoreDtos.Event event =
        new SofaScoreDtos.Event(
            991L,
            1_700_000_000L,
            new SofaScoreDtos.Team(10L, "Home", null, null),
            new SofaScoreDtos.Team(20L, "Away", null, null),
            new SofaScoreDtos.EventStatus("finished", "Finished", "finished"),
            new SofaScoreDtos.Score(2, null),
            new SofaScoreDtos.Score(1, null),
            new SofaScoreDtos.RoundInfo("Round 12"));

    var snapshot = mapper.toSnapshot(event);

    assertThat(snapshot.externalId()).isEqualTo("991");
    assertThat(snapshot.kickoffAt()).isEqualTo(Instant.ofEpochSecond(1_700_000_000L));
    assertThat(snapshot.statusCode()).isEqualTo("finished");
    assertThat(snapshot.homeScore()).isEqualTo(2);
    assertThat(snapshot.awayScore()).isEqualTo(1);
    assertThat(snapshot.roundName()).isEqualTo("Round 12");
  }

  @Test
  void mapsPeriodScoresAndMatchContext() {
    SofaScoreDtos.Event event =
        new SofaScoreDtos.Event(
            992L,
            1_700_000_100L,
            new SofaScoreDtos.Team(10L, "Home", null, null),
            new SofaScoreDtos.Team(20L, "Away", null, null),
            new SofaScoreDtos.EventStatus("afterpenalties", "After penalties", "finished"),
            new SofaScoreDtos.Score(2, 2, 1, 1, 2, 0, 4),
            new SofaScoreDtos.Score(2, 2, 0, 2, 2, 0, 3),
            new SofaScoreDtos.RoundInfo("Final"),
            new SofaScoreDtos.Venue(5L, "National Stadium",
                new SofaScoreDtos.City("Capital City")),
            new SofaScoreDtos.Referee(8L, "Referee Name"),
            42000,
            true,
            new SofaScoreDtos.TournamentRound(1, "Knockout stage", "final"));

    var snapshot = mapper.toSnapshot(event);

    assertThat(snapshot.homeScore()).isEqualTo(2);
    assertThat(snapshot.awayScore()).isEqualTo(2);
    assertThat(snapshot.homeHalfTimeScore()).isEqualTo(1);
    assertThat(snapshot.awayHalfTimeScore()).isZero();
    assertThat(snapshot.homePenaltyScore()).isEqualTo(4);
    assertThat(snapshot.awayPenaltyScore()).isEqualTo(3);
    assertThat(snapshot.roundName()).isEqualTo("Final");
    assertThat(snapshot.stageName()).isEqualTo("Knockout stage");
    assertThat(snapshot.venueName()).isEqualTo("National Stadium");
    assertThat(snapshot.venueCity()).isEqualTo("Capital City");
    assertThat(snapshot.refereeName()).isEqualTo("Referee Name");
    assertThat(snapshot.attendance()).isEqualTo(42000);
    assertThat(snapshot.neutralVenue()).isTrue();
  }

  @Test
  void ignoresMalformedEvents() {
    assertThat(
            mapper.toSnapshot(
                new SofaScoreDtos.Event(null, 1_700_000_000L, null, null, null, null, null, null)))
        .isNull();
  }
}
