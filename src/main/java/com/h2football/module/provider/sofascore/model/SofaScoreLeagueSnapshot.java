package com.h2football.module.provider.sofascore.model;

import java.util.List;

public record SofaScoreLeagueSnapshot(
    String externalId,
    String name,
    String slug,
    String categorySlug,
    List<SofaScoreSeasonSnapshot> seasons) {
  public SofaScoreLeagueSnapshot {
    seasons = seasons == null ? List.of() : List.copyOf(seasons);
  }

  public SofaScoreLeagueSnapshot(
      String externalId, String name, List<SofaScoreSeasonSnapshot> seasons) {
    this(externalId, name, null, null, seasons);
  }
}
