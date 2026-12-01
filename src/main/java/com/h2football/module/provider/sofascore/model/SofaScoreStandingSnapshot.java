package com.h2football.module.provider.sofascore.model;

public record SofaScoreStandingSnapshot(
    String externalTeamId,
    String teamName,
    String tableType,
    String groupName,
    Integer position,
    Integer matchesPlayed,
    Integer wins,
    Integer draws,
    Integer losses,
    Integer goalsFor,
    Integer goalsAgainst,
    Integer points,
    String promotion) {}
