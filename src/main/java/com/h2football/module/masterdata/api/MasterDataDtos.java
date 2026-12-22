package com.h2football.module.masterdata.api;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public final class MasterDataDtos {
  private MasterDataDtos() {}

  public record LeagueRequest(
      @NotBlank @Size(max = 80) String code, @NotBlank @Size(max = 160) String name) {}

  public record LeagueResponse(Long id, String code, String name) {}

  public record SeasonRequest(
      @NotNull @Positive Long leagueId,
      @NotBlank @Size(max = 30) String seasonCode,
      @NotBlank @Size(max = 80) String displayName,
      @NotNull LocalDate startDate,
      @NotNull LocalDate endDate) {}

  public record SeasonResponse(
      Long id,
      Long leagueId,
      String seasonCode,
      String displayName,
      LocalDate startDate,
      LocalDate endDate) {}

  public record TeamRequest(@NotBlank @Size(max = 160) String name) {}

  public record TeamResponse(
      Long id,
      String name,
      String code,
      String shortName,
      String displayName,
      String slug,
      String abbreviation,
      String logoUrl,
      String teamType,
      Long homeVenueId,
      String website,
      boolean active) {}
}
