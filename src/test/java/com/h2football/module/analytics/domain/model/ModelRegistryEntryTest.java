package com.h2football.module.analytics.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.h2football.module.identity.domain.model.Provider;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ModelRegistryEntryTest {
  @Test
  void registersAsChallengerAndSupportsPromotionAndRetirement() {
    ModelRegistryEntry entry = new ModelRegistryEntry(Provider.SOFASCORE, "model-v4", " New model ");
    assertThat(entry.getStatus()).isEqualTo(ModelRegistryStatus.CHALLENGER);
    assertThat(entry.getDescription()).isEqualTo("New model");

    Instant promotedAt = Instant.parse("2026-12-07T10:00:00Z");
    entry.promote(promotedAt);
    assertThat(entry.getStatus()).isEqualTo(ModelRegistryStatus.CHAMPION);
    assertThat(entry.getPromotedAt()).isEqualTo(promotedAt);

    Instant retiredAt = promotedAt.plusSeconds(60);
    entry.retire(retiredAt);
    assertThat(entry.getStatus()).isEqualTo(ModelRegistryStatus.RETIRED);
    assertThat(entry.getRetiredAt()).isEqualTo(retiredAt);
  }

  @Test
  void rejectsInvalidValuesAndIllegalTransitions() {
    assertThatThrownBy(() -> new ModelRegistryEntry(null, "v1", null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new ModelRegistryEntry(Provider.SOFASCORE, " ", null))
        .isInstanceOf(IllegalArgumentException.class);
    ModelRegistryEntry entry = new ModelRegistryEntry(Provider.SOFASCORE, "v1", null);
    assertThatThrownBy(() -> entry.retire(Instant.now()))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> entry.promote(null))
        .isInstanceOf(IllegalStateException.class);
  }
}
