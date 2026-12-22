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
 * SofaScore provider client. Every API request is preceded by navigation to its matching data page.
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
    if (region == null || !region.matches("[A-Za-z]{2}")) region = "EN";
    SofaScoreDtos.TournamentCatalogue response =
        fetch(
            SofaScorePageSpecs.leagueCatalogue(properties.getWebUrl(), region),
            "/api/v1/config/top-unique-tournaments/"
                + region.toUpperCase(java.util.Locale.ROOT)
                + "/football",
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
    SofaScoreDtos.SeasonsResponse response =
        fetch(
            SofaScorePageSpecs.seasons(properties.getWebUrl(), tournamentId),
            "/api/v1/unique-tournament/" + tournamentId + "/seasons",
            SofaScoreDtos.SeasonsResponse.class);
    return seasons(response);
  }

  @Override
  public List<SofaScoreDtos.Season> fetchSeasons(
      long tournamentId, String categorySlug, String tournamentSlug) {
    requirePositive(tournamentId, "tournamentId");
    SofaScoreDtos.SeasonsResponse response =
        fetch(
            SofaScorePageSpecs.seasons(
                properties.getWebUrl(), tournamentId, categorySlug, tournamentSlug),
            "/api/v1/unique-tournament/" + tournamentId + "/seasons",
            SofaScoreDtos.SeasonsResponse.class);
    return seasons(response);
  }

  private List<SofaScoreDtos.Season> seasons(SofaScoreDtos.SeasonsResponse response) {
    return response == null || response.seasons() == null
        ? List.of()
        : response.seasons().stream().filter(java.util.Objects::nonNull).toList();
  }

  @Override
  public List<SofaScoreDtos.StandingGroup> fetchStandings(
      long tournamentId, long seasonId, String categorySlug, String tournamentSlug) {
    String endpoint =
        "/api/v1/unique-tournament/" + tournamentId + "/season/" + seasonId + "/standings/total";
    SofaScoreDtos.StandingsResponse response =
        fetch(
            SofaScorePageSpecs.standings(
                properties.getWebUrl(), tournamentId, seasonId, categorySlug, tournamentSlug),
            endpoint,
            SofaScoreDtos.StandingsResponse.class);
    return response == null || response.standings() == null ? List.of() : response.standings();
  }

  @Override
  public List<SofaScoreDtos.Event> fetchEvents(
      long tournamentId,
      long seasonId,
      String categorySlug,
      String tournamentSlug,
      SofaScoreEventWindow window,
      int page) {
    if (window == null) throw new IllegalArgumentException("window must not be null");
    if (page < 0) throw new IllegalArgumentException("page must not be negative");
    String endpoint =
        "/api/v1/unique-tournament/"
            + tournamentId
            + "/season/"
            + seasonId
            + "/events/"
            + window.pathSegment()
            + "/"
            + page;
    SofaScoreDtos.EventsResponse response =
        fetch(
            SofaScorePageSpecs.events(
                properties.getWebUrl(),
                tournamentId,
                seasonId,
                categorySlug,
                tournamentSlug,
                window,
                page),
            endpoint,
            SofaScoreDtos.EventsResponse.class);
    return response == null || response.events() == null ? List.of() : response.events();
  }

  @Override
  public List<SofaScoreDtos.TournamentRound> fetchTournamentRounds(
      long tournamentId, long seasonId, String categorySlug, String tournamentSlug) {
    String endpoint =
        "/api/v1/unique-tournament/" + tournamentId + "/season/" + seasonId + "/rounds";
    SofaScoreDtos.TournamentRoundsResponse response =
        fetch(
            SofaScorePageSpecs.tournamentRounds(
                properties.getWebUrl(), tournamentId, seasonId, categorySlug, tournamentSlug),
            endpoint,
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
      long tournamentId,
      long seasonId,
      String categorySlug,
      String tournamentSlug,
      SofaScoreDtos.TournamentRound round,
      int page) {
    if (round == null || round.round() == null || round.round() <= 0) {
      throw new IllegalArgumentException("round must contain a positive round number");
    }
    if (page < 0) throw new IllegalArgumentException("page must not be negative");
    String endpoint =
        "/api/v1/unique-tournament/"
            + tournamentId
            + "/season/"
            + seasonId
            + "/events/round/"
            + round.round()
            + SofaScorePageSpecs.roundQuery(round, page);
    return fetch(
        SofaScorePageSpecs.eventsByRound(
            properties.getWebUrl(),
            tournamentId,
            seasonId,
            categorySlug,
            tournamentSlug,
            round,
            page),
        endpoint,
        SofaScoreDtos.EventsResponse.class);
  }

  @Override
  public SofaScoreDtos.EventStatisticsResponse fetchEventStatistics(long eventId) {
    return fetchEventResource(eventId, "statistics", SofaScoreDtos.EventStatisticsResponse.class);
  }

  @Override
  public SofaScoreDtos.EventLineupsResponse fetchEventLineups(long eventId) {
    return fetchEventResource(
        eventId,
        "lineups",
        SofaScoreDtos.EventLineupsResponse.class,
        () ->
            new SofaScoreDtos.EventLineupsResponse(
                false,
                new SofaScoreDtos.TeamLineup(null, List.of(), List.of()),
                new SofaScoreDtos.TeamLineup(null, List.of(), List.of())));
  }

  @Override
  public SofaScoreDtos.EventIncidentsResponse fetchEventIncidents(long eventId) {
    return fetchEventResource(
        eventId,
        "incidents",
        SofaScoreDtos.EventIncidentsResponse.class,
        () -> new SofaScoreDtos.EventIncidentsResponse(List.of()));
  }

  @Override
  public SofaScoreDtos.TeamPlayersResponse fetchTeamPlayers(long teamId) {
    requirePositive(teamId, "teamId");
    String endpoint = SofaScorePageSpecs.teamPlayersEndpoint(teamId);
    return fetch(
        SofaScorePageSpecs.teamPlayers(properties.getWebUrl(), teamId),
        endpoint,
        SofaScoreDtos.TeamPlayersResponse.class);
  }

  private <T> T fetchEventResource(long eventId, String resource, Class<T> responseType) {
    return fetchEventResource(eventId, resource, responseType, null);
  }

  private <T> T fetchEventResource(
      long eventId, String resource, Class<T> responseType, Supplier<T> notFoundFallback) {
    String endpoint = "/api/v1/event/" + eventId + "/" + resource;
    return fetch(
        SofaScorePageSpecs.eventDetails(properties.getWebUrl(), eventId, resource),
        endpoint,
        responseType,
        notFoundFallback);
  }

  private <T> T fetch(SofaScorePageSpec pageSpec, String endpoint, Class<T> responseType) {
    return fetch(pageSpec, endpoint, responseType, null);
  }

  private <T> T fetch(
      SofaScorePageSpec pageSpec, String endpoint, Class<T> responseType, Supplier<T> fallback) {
    SofaScoreSession session = apiClient.getSession();
    return fallback == null
        ? apiClient.fetch(session, pageSpec, endpoint, responseType)
        : apiClient.fetch(session, pageSpec, endpoint, responseType, fallback);
  }

  private static void requirePositive(long value, String field) {
    if (value <= 0) throw new IllegalArgumentException(field + " must be positive");
  }

  private static boolean selected(List<Long> ids, Long id) {
    return ids == null || ids.isEmpty() || ids.contains(id);
  }
}
