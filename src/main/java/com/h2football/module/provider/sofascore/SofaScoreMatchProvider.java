package com.h2football.module.provider.sofascore;

import com.h2football.module.provider.sofascore.client.SofaScoreClient;
import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import com.h2football.module.provider.sofascore.mapper.SofaScoreMatchMapper;
import com.h2football.module.provider.sofascore.mapper.SofaScoreStatisticsMapper;
import com.h2football.module.provider.sofascore.model.SofaScoreEventSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreEventWindow;
import com.h2football.module.provider.sofascore.model.SofaScoreStatisticSnapshot;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

@Component
public class SofaScoreMatchProvider {
  private final SofaScoreClient client;
  private final SofaScoreMatchMapper mapper;
  private final SofaScoreStatisticsMapper statisticsMapper;

  public SofaScoreMatchProvider(
      SofaScoreClient client,
      SofaScoreMatchMapper mapper,
      SofaScoreStatisticsMapper statisticsMapper) {
    this.client = client;
    this.mapper = mapper;
    this.statisticsMapper = statisticsMapper;
  }

  public <T> T withSession(Supplier<T> action) {
    return client.withSession(action);
  }

  public List<SofaScoreEventSnapshot> fetchEvents(
      long tournamentId,
      long seasonId,
      String categorySlug,
      String tournamentSlug,
      SofaScoreEventWindow window,
      int page) {
    return client
        .fetchEvents(tournamentId, seasonId, categorySlug, tournamentSlug, window, page)
        .stream()
        .map(mapper::toSnapshot)
        .filter(Objects::nonNull)
        .toList();
  }

  public List<SofaScoreDtos.TournamentRound> fetchRounds(
      long tournamentId, long seasonId, String categorySlug, String tournamentSlug) {
    return client.fetchTournamentRounds(tournamentId, seasonId, categorySlug, tournamentSlug);
  }

  public RoundEventsSnapshot fetchEventsByRound(
      long tournamentId,
      long seasonId,
      String categorySlug,
      String tournamentSlug,
      SofaScoreDtos.TournamentRound round,
      int page) {
    var response =
        client.fetchEventsByRound(
            tournamentId, seasonId, categorySlug, tournamentSlug, round, page);
    List<SofaScoreEventSnapshot> events =
        response.events() == null
            ? List.of()
            : response.events().stream()
                .map(event -> mapper.toSnapshot(event, round.round()))
                .filter(Objects::nonNull)
                .toList();
    return new RoundEventsSnapshot(events, Boolean.TRUE.equals(response.hasNextPage()));
  }

  public List<SofaScoreStatisticSnapshot> fetchStatistics(long eventId) {
    return statisticsMapper.toSnapshots(client.fetchEventStatistics(eventId));
  }

  public record RoundEventsSnapshot(List<SofaScoreEventSnapshot> events, boolean hasNextPage) {}
}
