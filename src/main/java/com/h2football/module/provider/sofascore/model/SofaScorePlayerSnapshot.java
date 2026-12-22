package com.h2football.module.provider.sofascore.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SofaScorePlayerSnapshot(
    String externalId,
    String name,
    String shortName,
    String slug,
    String position,
    Integer shirtNumber,
    String photoUrl,
    String firstName,
    String lastName,
    LocalDate dateOfBirth,
    Integer heightCm,
    BigDecimal weightKg,
    String preferredFoot,
    String nationality,
    String secondaryPosition) {
  public SofaScorePlayerSnapshot(
      String externalId, String name, String shortName, String slug, String position) {
    this(
        externalId,
        name,
        shortName,
        slug,
        position,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }

  public SofaScorePlayerSnapshot(
      String externalId,
      String name,
      String shortName,
      String slug,
      String position,
      Integer shirtNumber,
      String photoUrl) {
    this(
        externalId,
        name,
        shortName,
        slug,
        position,
        shirtNumber,
        photoUrl,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }
}
