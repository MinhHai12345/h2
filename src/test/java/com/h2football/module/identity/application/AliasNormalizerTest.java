package com.h2football.module.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AliasNormalizerTest {
  @Test
  void normalizesDiacriticsCaseAndPunctuation() {
    assertThat(AliasNormalizer.normalize("  Atlético   de-Madrid "))
        .isEqualTo("atletico de madrid");
  }

  @Test
  void returnsNullForBlankAliases() {
    assertThat(AliasNormalizer.normalize("  ")).isNull();
  }
}
