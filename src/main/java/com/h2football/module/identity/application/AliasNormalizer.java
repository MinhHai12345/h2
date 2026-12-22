package com.h2football.module.identity.application;

import java.text.Normalizer;
import java.util.Locale;

public final class AliasNormalizer {
  private AliasNormalizer() {}

  public static String normalize(String value) {
    if (value == null || value.isBlank()) return null;
    String decomposed = Normalizer.normalize(value.trim(), Normalizer.Form.NFD);
    String withoutMarks = decomposed.replaceAll("\\p{M}+", "");
    String normalized =
        withoutMarks
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", " ")
            .trim()
            .replaceAll("\\s+", " ");
    return normalized.isBlank() ? null : normalized;
  }
}
