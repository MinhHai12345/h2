package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ContentEvidenceValidatorTest {
  private final ContentEvidenceValidator validator = new ContentEvidenceValidator();

  @Test
  void acceptsOnlyContentThatPreservesEvidenceAndBaselineNumbers() {
    var result =
        validator.validate(
            "Data preview: Home vs Away",
            "Home xG 1.65, Away xG 1.10. Probability 72.0%.",
            "Baseline",
            "xG 1.65 and 1.10; probability 72.0%.",
            List.of(
                new ContentGenerationProvider.EvidenceItem(
                    "home_xg", "Home xG", "1.65", "homeExpectedGoals"),
                new ContentGenerationProvider.EvidenceItem(
                    "away_xg", "Away xG", "1.10", "awayExpectedGoals"),
                new ContentGenerationProvider.EvidenceItem(
                    "home_probability", "Home win", "72.0", "homeWinProbability")));
    assertThat(result.valid()).isTrue();
  }

  @Test
  void rejectsUnsupportedNumbersMissingEvidenceAndOversizedFields() {
    var result =
        validator.validate(
            "Data preview",
            "Home xG 1.65. There are 99 reasons.",
            "Baseline",
            "Home xG 1.65.",
            List.of(
                new ContentGenerationProvider.EvidenceItem(
                    "home_xg", "Home xG", "1.65", "homeExpectedGoals"),
                new ContentGenerationProvider.EvidenceItem(
                    "away_xg", "Away xG", "1.10", "awayExpectedGoals")));
    assertThat(result.valid()).isFalse();
    assertThat(result.errors()).contains("UNSUPPORTED_NUMERIC_CLAIM", "EVIDENCE_VALUE_MISSING");
  }
}
