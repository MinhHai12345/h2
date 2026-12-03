package com.h2football.module.provider.sofascore.client;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import com.h2football.module.provider.sofascore.model.SofaScoreEventWindow;
import java.util.List;
import java.util.Locale;

public final class SofaScorePageSpecs {
  private SofaScorePageSpecs() {}

  public static SofaScorePageSpec leagueCatalogue(String webUrl, String region) {
    String normalizedRegion =
        region == null || !region.matches("[A-Za-z]{2}") ? "EN" : region.toUpperCase(Locale.ROOT);
    String base = normalizeBaseUrl(webUrl);
    return new SofaScorePageSpec(
        base + "/football",
        List.of(
            SofaScoreEndpointSpec.required(
                "/api/v1/config/top-unique-tournaments/" + normalizedRegion + "/football"),
            SofaScoreEndpointSpec.pattern("^/api/v1/unique-tournament/(\\d+)/seasons$")));
  }

  public static SofaScorePageSpec standings(
      String webUrl,
      long tournamentId,
      long seasonId,
      String categorySlug,
      String tournamentSlug) {
    requirePositive(tournamentId, "tournamentId");
    requirePositive(seasonId, "seasonId");
    String normalizedCategorySlug = requireSlug(categorySlug, "categorySlug");
    String normalizedTournamentSlug = requireSlug(tournamentSlug, "tournamentSlug");
    String base = normalizeBaseUrl(webUrl);
    return new SofaScorePageSpec(
        base
            + "/football/tournament/"
            + normalizedCategorySlug
            + "/"
            + normalizedTournamentSlug
            + "/"
            + tournamentId
            + "#id:"
            + seasonId,
        List.of(
            SofaScoreEndpointSpec.required(
                "/api/v1/unique-tournament/"
                    + tournamentId
                    + "/season/"
                    + seasonId
                    + "/standings/total")));
  }

  private static String requireSlug(String value, String field) {
    if (value == null || !value.matches("[a-z0-9]+(?:-[a-z0-9]+)*")) {
      throw new IllegalArgumentException(field + " must be a valid SofaScore slug");
    }
    return value;
  }

  public static SofaScorePageSpec tournamentRounds(
      String webUrl,
      long tournamentId,
      long seasonId,
      String categorySlug,
      String tournamentSlug) {
    requirePositive(tournamentId, "tournamentId");
    requirePositive(seasonId, "seasonId");
    String normalizedCategorySlug = requireSlug(categorySlug, "categorySlug");
    String normalizedTournamentSlug = requireSlug(tournamentSlug, "tournamentSlug");
    String base = normalizeBaseUrl(webUrl);
    return new SofaScorePageSpec(
        base
            + "/football/tournament/"
            + normalizedCategorySlug
            + "/"
            + normalizedTournamentSlug
            + "/"
            + tournamentId
            + "#id:"
            + seasonId,
        List.of(
            SofaScoreEndpointSpec.required(
                "/api/v1/unique-tournament/" + tournamentId + "/season/" + seasonId + "/rounds")));
  }

  public static SofaScorePageSpec eventsByRound(
      String webUrl,
      long tournamentId,
      long seasonId,
      String categorySlug,
      String tournamentSlug,
      SofaScoreDtos.TournamentRound round,
      int page) {
    requirePositive(tournamentId, "tournamentId");
    requirePositive(seasonId, "seasonId");
    if (round == null || round.round() == null || round.round() <= 0) {
      throw new IllegalArgumentException("round number must be positive");
    }
    if (page < 0) {
      throw new IllegalArgumentException("page must not be negative");
    }
    String normalizedCategorySlug = requireSlug(categorySlug, "categorySlug");
    String normalizedTournamentSlug = requireSlug(tournamentSlug, "tournamentSlug");
    String endpoint =
        "/api/v1/unique-tournament/"
            + tournamentId
            + "/season/"
            + seasonId
            + "/events/round/"
            + round.round()
            + roundQuery(round, page);
    String base = normalizeBaseUrl(webUrl);
    return new SofaScorePageSpec(
        base
            + "/football/tournament/"
            + normalizedCategorySlug
            + "/"
            + normalizedTournamentSlug
            + "/"
            + tournamentId
            + "#id:"
            + seasonId,
        List.of(SofaScoreEndpointSpec.required(endpoint)));
  }

  public static String roundQuery(SofaScoreDtos.TournamentRound round, int page) {
    if (round == null) {
      throw new IllegalArgumentException("round must not be null");
    }
    if (page < 0) {
      throw new IllegalArgumentException("page must not be negative");
    }
    StringBuilder query = new StringBuilder("?page=").append(page);
    if (round.slug() != null && !round.slug().isBlank()) {
      query
          .append("&slug=")
          .append(
              java.net.URLEncoder.encode(
                  round.slug(), java.nio.charset.StandardCharsets.UTF_8));
    }
    if (round.prefix() != null && !round.prefix().isBlank()) {
      query
          .append("&prefix=")
          .append(
              java.net.URLEncoder.encode(
                  round.prefix(), java.nio.charset.StandardCharsets.UTF_8));
    }
    return query.toString();
  }

  public static SofaScorePageSpec events(
      String webUrl,
      long tournamentId,
      long seasonId,
      String categorySlug,
      String tournamentSlug,
      SofaScoreEventWindow window,
      int page) {
    requirePositive(tournamentId, "tournamentId");
    requirePositive(seasonId, "seasonId");
    String normalizedCategorySlug = requireSlug(categorySlug, "categorySlug");
    String normalizedTournamentSlug = requireSlug(tournamentSlug, "tournamentSlug");
    if (window == null) throw new IllegalArgumentException("window must not be null");
    if (page < 0) throw new IllegalArgumentException("page must not be negative");
    String base = normalizeBaseUrl(webUrl);
    String endpoint =
        "/api/v1/unique-tournament/"
            + tournamentId
            + "/season/"
            + seasonId
            + "/events/"
            + window.pathSegment()
            + "/"
            + page;
    return new SofaScorePageSpec(
        base
            + "/football/tournament/"
            + normalizedCategorySlug
            + "/"
            + normalizedTournamentSlug
            + "/"
            + tournamentId
            + "#id:"
            + seasonId,
        List.of(SofaScoreEndpointSpec.required(endpoint)));
  }

  public static String eventStatisticsEndpoint(long eventId) {
    return eventEndpoint(eventId, "statistics");
  }

  public static String eventLineupsEndpoint(long eventId) {
    return eventEndpoint(eventId, "lineups");
  }

  public static String eventIncidentsEndpoint(long eventId) {
    return eventEndpoint(eventId, "incidents");
  }

  public static String teamPlayersEndpoint(long teamId) {
    requirePositive(teamId, "teamId");
    return "/api/v1/team/" + teamId + "/players";
  }

  private static String eventEndpoint(long eventId, String resource) {
    requirePositive(eventId, "eventId");
    return "/api/v1/event/" + eventId + "/" + resource;
  }

  private static String normalizeBaseUrl(String value) {
    if (value == null || value.isBlank())
      throw new IllegalArgumentException("SofaScore web URL must not be blank");
    String base = value.trim().replaceAll("/+$", "");
    if (!base.startsWith("https://") && !base.startsWith("http://")) {
      throw new IllegalArgumentException("SofaScore web URL must use HTTP or HTTPS");
    }
    return base;
  }

  private static void requirePositive(long value, String field) {
    if (value <= 0) throw new IllegalArgumentException(field + " must be positive");
  }
}
