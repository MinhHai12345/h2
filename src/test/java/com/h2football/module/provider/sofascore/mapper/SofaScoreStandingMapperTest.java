package com.h2football.module.provider.sofascore.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import java.util.List;
import org.junit.jupiter.api.Test;

class SofaScoreStandingMapperTest {
  private final SofaScoreStandingMapper mapper =
      new SofaScoreStandingMapper(new SofaScoreMasterDataMapper());

  @Test
  void mapsCompleteStandingRowsAndPromotionMetadata() {
    var groups =
        List.of(
            new SofaScoreDtos.StandingGroup(
                123L,
                "total",
                "Premier League 26/27",
                List.of(
                    new SofaScoreDtos.StandingRow(
                        1,
                        new SofaScoreDtos.Team(17L, "Manchester City", "man-city", "Man City"),
                        9,
                        8,
                        0,
                        1,
                        20,
                        5,
                        24,
                        new SofaScoreDtos.Promotion("Champions League", 1L)))));
    var result = mapper.toSnapshots(groups);

    assertThat(result).hasSize(1);
    assertThat(result.get(0).externalTeamId()).isEqualTo("17");
    assertThat(result.get(0).teamName()).isEqualTo("Manchester City");
    assertThat(result.get(0).tableType()).isEqualTo("total");
    assertThat(result.get(0).groupName()).isEqualTo("Premier League 26/27");
    assertThat(result.get(0).position()).isEqualTo(1);
    assertThat(result.get(0).matchesPlayed()).isEqualTo(9);
    assertThat(result.get(0).goalsFor()).isEqualTo(20);
    assertThat(result.get(0).goalsAgainst()).isEqualTo(5);
    assertThat(result.get(0).points()).isEqualTo(24);
    assertThat(result.get(0).promotion()).isEqualTo("Champions League");
  }

  @Test
  void ignoresRowsWithoutValidTeamOrPosition() {
    var groups =
        List.of(
            new SofaScoreDtos.StandingGroup(
                null,
                null,
                null,
                List.of(
                    new SofaScoreDtos.StandingRow(
                        0, null, null, null, null, null, null, null, null, null),
                    new SofaScoreDtos.StandingRow(
                        1,
                        new SofaScoreDtos.Team(0L, "Invalid", null, null),
                        1,
                        1,
                        0,
                        0,
                        1,
                        0,
                        3,
                        null))));
    assertThat(mapper.toSnapshots(groups)).isEmpty();
  }
}
