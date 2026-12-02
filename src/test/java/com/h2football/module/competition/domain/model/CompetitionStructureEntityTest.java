package com.h2football.module.competition.domain.model;

import static org.junit.jupiter.api.Assertions.*;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CompetitionStructureEntityTest {
  @Test void rejectsInvalidStageDateRange() {
    League league = new League("TEST", "Test League");
    Season season = new Season(league, "2026", "2026", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
    assertThrows(IllegalArgumentException.class, () -> new CompetitionStage(season, "REG", "Regular",
        CompetitionStageType.REGULAR_SEASON, 1, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 7, 1)));
  }
  @Test void rejectsRoundWithoutPositiveNumber() {
    League league = new League("TEST", "Test League");
    Season season = new Season(league, "2026", "2026", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
    CompetitionStage stage = new CompetitionStage(season, "REG", "Regular",
        CompetitionStageType.REGULAR_SEASON, 1, null, null);
    assertThrows(IllegalArgumentException.class, () -> new CompetitionRound(stage, "R0", "Round 0", 0, null, null));
  }
}
