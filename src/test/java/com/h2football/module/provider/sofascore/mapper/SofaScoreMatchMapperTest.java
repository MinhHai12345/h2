package com.h2football.module.provider.sofascore.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class SofaScoreMatchMapperTest {
  private final SofaScoreMatchMapper mapper = new SofaScoreMatchMapper();

  @Test
  void mapsCompleteFinishedEventSnapshot() {
    SofaScoreDtos.Event event =
        new SofaScoreDtos.Event(
            991L,
            1_700_000_000L,
            new SofaScoreDtos.Team(10L, "Home", null, null),
            new SofaScoreDtos.Team(20L, "Away", null, null),
            new SofaScoreDtos.EventStatus(100, "Ended", "finished"),
            new SofaScoreDtos.Score(4, 4, 1, 3, 4, 0, null),
            new SofaScoreDtos.Score(1, 1, 0, 1, 1, 0, null),
            new SofaScoreDtos.RoundInfo(2),
            new SofaScoreDtos.Venue(5L, "National Stadium", new SofaScoreDtos.City("Capital City")),
            new SofaScoreDtos.Referee(8L, "Referee Name"),
            42000,
            false,
            new SofaScoreDtos.TournamentRound(2, "Round 2", "round-2"),
            "wdbsCdb",
            "vfb-stuttgart-1-fc-koln",
            1);

    var snapshot = mapper.toSnapshot(event);

    assertThat(snapshot.externalId()).isEqualTo("991");
    assertThat(snapshot.kickoffAt()).isEqualTo(Instant.ofEpochSecond(1_700_000_000L));
    assertThat(snapshot.statusCode()).isEqualTo("finished");
    assertThat(snapshot.providerStatusCode()).isEqualTo(100);
    assertThat(snapshot.providerStatusDescription()).isEqualTo("Ended");
    assertThat(snapshot.winnerCode()).isEqualTo(1);
    assertThat(snapshot.customId()).isEqualTo("wdbsCdb");
    assertThat(snapshot.slug()).isEqualTo("vfb-stuttgart-1-fc-koln");
    assertThat(snapshot.round()).isEqualTo(2);
    assertThat(snapshot.homeScore()).isEqualTo(4);
    assertThat(snapshot.awayScore()).isEqualTo(1);
    assertThat(snapshot.homeHalfTimeScore()).isEqualTo(1);
    assertThat(snapshot.awayHalfTimeScore()).isZero();
    assertThat(snapshot.homeSecondHalfScore()).isEqualTo(3);
    assertThat(snapshot.awaySecondHalfScore()).isEqualTo(1);
    assertThat(snapshot.homeNormalTimeScore()).isEqualTo(4);
    assertThat(snapshot.awayNormalTimeScore()).isEqualTo(1);
    assertThat(snapshot.venueName()).isEqualTo("National Stadium");
    assertThat(snapshot.venueCity()).isEqualTo("Capital City");
    assertThat(snapshot.refereeName()).isEqualTo("Referee Name");
    assertThat(snapshot.attendance()).isEqualTo(42000);
    assertThat(snapshot.neutralVenue()).isFalse();
  }

  @Test
  void usesSyncRoundWhenEventDoesNotContainRoundInformation() {
    SofaScoreDtos.Event event =
        new SofaScoreDtos.Event(
            992L,
            1_700_000_100L,
            new SofaScoreDtos.Team(10L, "Home", null, null),
            new SofaScoreDtos.Team(20L, "Away", null, null),
            null,
            null,
            null,
            null);

    assertThat(mapper.toSnapshot(event, 7).round()).isEqualTo(7);
  }

  @Test
  void prefersRoundNumberFromEventOverSyncRound() {
    SofaScoreDtos.Event event =
        new SofaScoreDtos.Event(
            993L,
            1_700_000_100L,
            new SofaScoreDtos.Team(10L, "Home", null, null),
            new SofaScoreDtos.Team(20L, "Away", null, null),
            null,
            null,
            null,
            new SofaScoreDtos.RoundInfo(8));

    assertThat(mapper.toSnapshot(event, 7).round()).isEqualTo(8);
  }

  @Test
  void ignoresMalformedEvents() {
    assertThat(
            mapper.toSnapshot(
                new SofaScoreDtos.Event(null, 1_700_000_000L, null, null, null, null, null, null)))
        .isNull();
  }
}
