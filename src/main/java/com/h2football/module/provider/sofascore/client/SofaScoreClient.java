package com.h2football.module.provider.sofascore.client;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import com.h2football.module.provider.sofascore.dto.SofaScoreLeagueCatalogue;
import com.h2football.module.provider.sofascore.model.SofaScoreEventWindow;
import java.util.List;
import java.util.function.Supplier;

public interface SofaScoreClient {
  <T> T withSession(Supplier<T> action);

  SofaScoreLeagueCatalogue fetchLeagueCatalogue(List<Long> selectedTournamentIds);

  List<SofaScoreDtos.Season> fetchSeasons(long tournamentId);

  List<SofaScoreDtos.Season> fetchSeasons(
      long tournamentId, String categorySlug, String tournamentSlug);

  List<SofaScoreDtos.StandingGroup> fetchStandings(
      long tournamentId, long seasonId, String categorySlug, String tournamentSlug);

  List<SofaScoreDtos.Event> fetchEvents(
      long tournamentId,
      long seasonId,
      String categorySlug,
      String tournamentSlug,
      SofaScoreEventWindow window,
      int page);

  List<SofaScoreDtos.TournamentRound> fetchTournamentRounds(
      long tournamentId, long seasonId, String categorySlug, String tournamentSlug);

  SofaScoreDtos.EventsResponse fetchEventsByRound(
      long tournamentId,
      long seasonId,
      String categorySlug,
      String tournamentSlug,
      SofaScoreDtos.TournamentRound round,
      int page);

  SofaScoreDtos.EventStatisticsResponse fetchEventStatistics(long eventId);

  SofaScoreDtos.EventLineupsResponse fetchEventLineups(long eventId);

  SofaScoreDtos.EventIncidentsResponse fetchEventIncidents(long eventId);

  SofaScoreDtos.TeamPlayersResponse fetchTeamPlayers(long teamId);
}
