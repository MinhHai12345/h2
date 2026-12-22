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
    return new SofaScorePageSpec(
        normalizeBaseUrl(webUrl) + "/football",
        List.of(
            SofaScoreEndpointSpec.required(
                "/api/v1/config/top-unique-tournaments/" + normalizedRegion + "/football"),
            SofaScoreEndpointSpec.pattern("^/api/v1/unique-tournament/(\\d+)/seasons$")));
  }

  /** Loads the canonical tournament page before requesting its season metadata. */
  public static SofaScorePageSpec seasons(
      String webUrl, long tournamentId, String categorySlug, String tournamentSlug) {
    requirePositive(tournamentId, "tournamentId");
    String url =
        normalizeBaseUrl(webUrl)
            + "/football/tournament/"
            + requireSlug(categorySlug, "categorySlug")
            + "/"
            + requireSlug(tournamentSlug, "tournamentSlug")
            + "/"
            + tournamentId;
    return new SofaScorePageSpec(
        url,
        List.of(
            SofaScoreEndpointSpec.required(
                "/api/v1/unique-tournament/" + tournamentId + "/seasons")));
  }

  /** Fallback for callers that have not yet resolved provider slug metadata. */
  public static SofaScorePageSpec seasons(String webUrl, long tournamentId) {
    requirePositive(tournamentId, "tournamentId");
    return new SofaScorePageSpec(
        normalizeBaseUrl(webUrl) + "/football",
        List.of(
            SofaScoreEndpointSpec.required(
                "/api/v1/unique-tournament/" + tournamentId + "/seasons")));
  }

  public static SofaScorePageSpec standings(
      String webUrl, long tournamentId, long seasonId, String categorySlug, String tournamentSlug) {
    return tournamentSeasonPage(
        webUrl,
        tournamentId,
        seasonId,
        categorySlug,
        tournamentSlug,
        "/api/v1/unique-tournament/" + tournamentId + "/season/" + seasonId + "/standings/total");
  }

  public static SofaScorePageSpec tournamentRounds(
      String webUrl, long tournamentId, long seasonId, String categorySlug, String tournamentSlug) {
    return tournamentSeasonPage(
        webUrl,
        tournamentId,
        seasonId,
        categorySlug,
        tournamentSlug,
        "/api/v1/unique-tournament/" + tournamentId + "/season/" + seasonId + "/rounds");
  }

  public static SofaScorePageSpec eventsByRound(
      String webUrl,
      long tournamentId,
      long seasonId,
      String categorySlug,
      String tournamentSlug,
      SofaScoreDtos.TournamentRound round,
      int page) {
    if (round == null || round.round() == null || round.round() <= 0) {
      throw new IllegalArgumentException("round number must be positive");
    }
    if (page < 0) throw new IllegalArgumentException("page must not be negative");
    String endpoint =
        "/api/v1/unique-tournament/"
            + tournamentId
            + "/season/"
            + seasonId
            + "/events/round/"
            + round.round()
            + roundQuery(round, page);
    return tournamentSeasonPage(
        webUrl, tournamentId, seasonId, categorySlug, tournamentSlug, endpoint);
  }

  public static String roundQuery(SofaScoreDtos.TournamentRound round, int page) {
    if (round == null) throw new IllegalArgumentException("round must not be null");
    if (page < 0) throw new IllegalArgumentException("page must not be negative");
    StringBuilder query = new StringBuilder("?page=").append(page);
    if (round.slug() != null && !round.slug().isBlank()) {
      query
          .append("&slug=")
          .append(
              java.net.URLEncoder.encode(round.slug(), java.nio.charset.StandardCharsets.UTF_8));
    }
    if (round.prefix() != null && !round.prefix().isBlank()) {
      query
          .append("&prefix=")
          .append(
              java.net.URLEncoder.encode(round.prefix(), java.nio.charset.StandardCharsets.UTF_8));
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
    if (window == null) throw new IllegalArgumentException("window must not be null");
    if (page < 0) throw new IllegalArgumentException("page must not be negative");
    return tournamentSeasonPage(
        webUrl,
        tournamentId,
        seasonId,
        categorySlug,
        tournamentSlug,
        "/api/v1/unique-tournament/"
            + tournamentId
            + "/season/"
            + seasonId
            + "/events/"
            + window.pathSegment()
            + "/"
            + page);
  }

  public static SofaScorePageSpec eventDetails(String webUrl, long eventId, String resource) {
    requirePositive(eventId, "eventId");
    if (resource == null || !List.of("statistics", "lineups", "incidents").contains(resource)) {
      throw new IllegalArgumentException("Unsupported event resource");
    }
    return new SofaScorePageSpec(
        normalizeBaseUrl(webUrl) + "/football/match/" + eventId,
        List.of(SofaScoreEndpointSpec.required(eventEndpoint(eventId, resource))));
  }

  public static SofaScorePageSpec teamPlayers(String webUrl, long teamId) {
    requirePositive(teamId, "teamId");
    return new SofaScorePageSpec(
        normalizeBaseUrl(webUrl) + "/football/team/" + teamId,
        List.of(SofaScoreEndpointSpec.required(teamPlayersEndpoint(teamId))));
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

  private static SofaScorePageSpec tournamentSeasonPage(
      String webUrl,
      long tournamentId,
      long seasonId,
      String categorySlug,
      String tournamentSlug,
      String endpoint) {
    requirePositive(tournamentId, "tournamentId");
    requirePositive(seasonId, "seasonId");
    String category = requireSlug(categorySlug, "categorySlug");
    String tournament = requireSlug(tournamentSlug, "tournamentSlug");
    String url =
        normalizeBaseUrl(webUrl)
            + "/football/tournament/"
            + category
            + "/"
            + tournament
            + "/"
            + tournamentId
            + "#id:"
            + seasonId;
    return new SofaScorePageSpec(url, List.of(SofaScoreEndpointSpec.required(endpoint)));
  }

  private static String eventEndpoint(long eventId, String resource) {
    requirePositive(eventId, "eventId");
    return "/api/v1/event/" + eventId + "/" + resource;
  }

  private static String requireSlug(String value, String field) {
    if (value == null || !value.matches("[a-z0-9]+(?:-[a-z0-9]+)*")) {
      throw new IllegalArgumentException(field + " must be a valid SofaScore slug");
    }
    return value;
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
