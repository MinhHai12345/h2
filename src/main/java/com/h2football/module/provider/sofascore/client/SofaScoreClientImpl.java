package com.h2football.module.provider.sofascore.client;

import com.h2football.module.provider.sofascore.SofaScoreProperties;
import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import com.h2football.module.provider.sofascore.dto.SofaScoreLeagueCatalogue;
import com.h2football.module.provider.sofascore.model.SofaScoreEventWindow;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * SofaScore provider client. All requests use the application-managed shared browser session;
 * this class never creates, navigates, or closes a Playwright Page.
 */
@Component
public class SofaScoreClientImpl implements SofaScoreClient {
  private final SofaScoreApiClient apiClient;
  private final SofaScoreProperties properties;

  public SofaScoreClientImpl(SofaScoreApiClient apiClient, SofaScoreProperties properties) {
    this.apiClient = apiClient;
    this.properties = properties;
  }

  @Override
  public <T> T withSession(Supplier<T> action) {
    apiClient.getSession();
    return action.get();
  }

  @Override
  public SofaScoreLeagueCatalogue fetchLeagueCatalogue(List<Long> selectedTournamentIds) {
    String region = properties.getRegion();
    if (region == null || !region.matches("[A-Za-z]{2}")) {
      region = "EN";
    }
    SofaScoreDtos.TournamentCatalogue response = fetch(
        "/api/v1/config/top-unique-tournaments/" + region.toUpperCase() + "/football",
        SofaScoreDtos.TournamentCatalogue.class);
    List<SofaScoreDtos.Tournament> tournaments =
        response == null || response.uniqueTournaments() == null
            ? List.of()
            : response.uniqueTournaments().stream()
                .filter(java.util.Objects::nonNull)
                .filter(item -> item.id() != null && item.id() > 0)
                .filter(item -> selected(selectedTournamentIds, item.id()))
                .toList();
    return new SofaScoreLeagueCatalogue(tournaments, Map.of());
  }

  @Override
  public List<SofaScoreDtos.Season> fetchSeasons(long tournamentId) {
    requirePositive(tournamentId, "tournamentId");
    SofaScoreDtos.SeasonsResponse response = fetch(
        "/api/v1/unique-tournament/" + tournamentId + "/seasons",
        SofaScoreDtos.SeasonsResponse.class);
    return response == null || response.seasons() == null
        ? List.of()
        : response.seasons().stream().filter(java.util.Objects::nonNull).toList();
  }

  @Override
  public List<SofaScoreDtos.StandingGroup> fetchStandings(
      long tournamentId, long seasonId, String categorySlug, String tournamentSlug) {
    requireTournamentSeason(tournamentId, seasonId, categorySlug, tournamentSlug);
    SofaScoreDtos.StandingsResponse response = fetch(
        "/api/v1/unique-tournament/" + tournamentId + "/season/" + seasonId + "/standings/total",
        SofaScoreDtos.StandingsResponse.class);
    return response == null || response.standings() == null ? List.of() : response.standings();
  }

  @Override
  public List<SofaScoreDtos.Event> fetchEvents(
      long tournamentId, long seasonId, String categorySlug, String tournamentSlug,
      SofaScoreEventWindow window, int page) {
    requireTournamentSeason(tournamentId, seasonId, categorySlug, tournamentSlug);
    if (window == null) throw new IllegalArgumentException("window must not be null");
    if (page < 0) throw new IllegalArgumentException("page must not be negative");
    SofaScoreDtos.EventsResponse response = fetch(
        "/api/v1/unique-tournament/" + tournamentId + "/season/" + seasonId
            + "/events/" + window.pathSegment() + "/" + page,
        SofaScoreDtos.EventsResponse.class);
    return response == null || response.events() == null ? List.of() : response.events();
  }

  @Override
  public List<SofaScoreDtos.TournamentRound> fetchTournamentRounds(
      long tournamentId, long seasonId, String categorySlug, String tournamentSlug) {
    requireTournamentSeason(tournamentId, seasonId, categorySlug, tournamentSlug);
    SofaScoreDtos.TournamentRoundsResponse response = fetch(
        "/api/v1/unique-tournament/" + tournamentId + "/season/" + seasonId + "/rounds",
        SofaScoreDtos.TournamentRoundsResponse.class);
    return response == null || response.rounds() == null
        ? List.of()
        : response.rounds().stream()
            .filter(java.util.Objects::nonNull)
            .filter(round -> round.round() != null && round.round() > 0)
            .toList();
  }

  @Override
  public SofaScoreDtos.EventsResponse fetchEventsByRound(
      long tournamentId, long seasonId, String categorySlug, String tournamentSlug,
      SofaScoreDtos.TournamentRound round, int page) {
    requireTournamentSeason(tournamentId, seasonId, categorySlug, tournamentSlug);
    if (round == null || round.round() == null || round.round() <= 0) {
      throw new IllegalArgumentException("round must contain a positive round number");
    }
    if (page < 0) throw new IllegalArgumentException("page must not be negative");
    StringBuilder endpoint = new StringBuilder(
        "/api/v1/unique-tournament/" + tournamentId + "/season/" + seasonId
            + "/events/round/" + round.round() + "?page=" + page);
    appendQuery(endpoint, "slug", round.slug());
    appendQuery(endpoint, "prefix", round.prefix());
    return fetch(endpoint.toString(), SofaScoreDtos.EventsResponse.class);
  }

  @Override
  public SofaScoreDtos.EventStatisticsResponse fetchEventStatistics(long eventId) {
    return fetchEventResource(eventId, "statistics", SofaScoreDtos.EventStatisticsResponse.class);
  }

  @Override
  public SofaScoreDtos.EventLineupsResponse fetchEventLineups(long eventId) {
    return fetchEventResource(eventId, "lineups", SofaScoreDtos.EventLineupsResponse.class);
  }

  @Override
  public SofaScoreDtos.EventIncidentsResponse fetchEventIncidents(long eventId) {
    return fetchEventResource(eventId, "incidents", SofaScoreDtos.EventIncidentsResponse.class);
  }

  @Override
  public SofaScoreDtos.TeamPlayersResponse fetchTeamPlayers(long teamId) {
    requirePositive(teamId, "teamId");
    return fetch("/api/v1/team/" + teamId + "/players", SofaScoreDtos.TeamPlayersResponse.class);
  }

  private <T> T fetchEventResource(long eventId, String resource, Class<T> responseType) {
    requirePositive(eventId, "eventId");
    String endpoint = "/api/v1/event/" + eventId + "/" + resource;
    if ("lineups".equals(resource)) {
      return apiClient.fetch(
          apiClient.getSession(),
          endpoint,
          responseType,
          () -> responseType.cast(new SofaScoreDtos.EventLineupsResponse(
              false,
              new SofaScoreDtos.TeamLineup(null, List.of(), List.of()),
              new SofaScoreDtos.TeamLineup(null, List.of(), List.of()))));
    }
    if ("incidents".equals(resource)) {
      return apiClient.fetch(
          apiClient.getSession(),
          endpoint,
          responseType,
          () -> responseType.cast(new SofaScoreDtos.EventIncidentsResponse(List.of())));
    }
    return fetch(endpoint, responseType);
  }

  private <T> T fetch(String endpoint, Class<T> responseType) {
    return apiClient.fetch(apiClient.getSession(), endpoint, responseType);
  }

  private static void requireTournamentSeason(
      long tournamentId, long seasonId, String categorySlug, String tournamentSlug) {
    requirePositive(tournamentId, "tournamentId");
    requirePositive(seasonId, "seasonId");
    requireSlug(categorySlug, "categorySlug");
    requireSlug(tournamentSlug, "tournamentSlug");
  }

  private static void requireSlug(String value, String field) {
    if (value == null || !value.matches("[a-z0-9]+(?:-[a-z0-9]+)*")) {
      throw new IllegalArgumentException(field + " must be a valid SofaScore slug");
    }
  }

  private static void requirePositive(long value, String field) {
    if (value <= 0) throw new IllegalArgumentException(field + " must be positive");
  }

  private static boolean selected(List<Long> ids, Long id) {
    return ids == null || ids.isEmpty() || ids.contains(id);
  }

  private static void appendQuery(StringBuilder endpoint, String name, String value) {
    if (value != null && !value.isBlank()) {
      endpoint.append('&').append(name).append('=')
          .append(java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8));
    }
  }
}
