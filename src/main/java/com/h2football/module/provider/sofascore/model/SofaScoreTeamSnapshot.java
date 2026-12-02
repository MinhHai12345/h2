package com.h2football.module.provider.sofascore.model;

public record SofaScoreTeamSnapshot(
    String externalId, String name, String shortName, String slug, String logoUrl) {
  public SofaScoreTeamSnapshot(String externalId, String name) {
    this(externalId, name, null, null, null);
  }
}
