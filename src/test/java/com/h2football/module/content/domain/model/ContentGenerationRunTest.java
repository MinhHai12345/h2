package com.h2football.module.content.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ContentGenerationRunTest {
  @Test
  void acceptsExplicitZeroCostForSkippedGeneration() {
    ContentGenerationRun run =
        new ContentGenerationRun(
            mock(ContentDraft.class),
            "skipped",
            null,
            null,
            null,
            null,
            0,
            BigDecimal.ZERO,
            null,
            "CIRCUIT_OPEN");

    assertThat(run.getStatus()).isEqualTo("SKIPPED");
    assertThat(run.getEstimatedCostUsd()).isEqualByComparingTo(BigDecimal.ZERO);
  }

  @Test
  void rejectsNegativeTokenUsageAndOutOfRangeQualityScores() {
    ContentDraft draft = mock(ContentDraft.class);

    assertThatThrownBy(
            () ->
                new ContentGenerationRun(
                    draft, "SUCCEEDED", "provider", "model", -1, 10, 20, BigDecimal.ZERO, 80, null))
        .isInstanceOf(IllegalArgumentException.class);

    assertThatThrownBy(
            () ->
                new ContentGenerationRun(
                    draft,
                    "SUCCEEDED",
                    "provider",
                    "model",
                    10,
                    10,
                    20,
                    BigDecimal.ZERO,
                    101,
                    null))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
