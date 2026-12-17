package com.h2football.module.provider.sofascore;

import com.h2football.module.provider.sofascore.client.SofaScoreClient;
import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import com.h2football.module.provider.sofascore.dto.SofaScoreLeagueCatalogue;
import com.h2football.module.provider.sofascore.mapper.SofaScoreMasterDataMapper;
import com.h2football.module.provider.sofascore.mapper.SofaScoreStandingMapper;
import com.h2football.module.provider.sofascore.model.SofaScoreEventWindow;
import com.h2football.module.provider.sofascore.model.SofaScoreLeagueSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScorePlayerSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreStandingSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreSeasonSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreTeamSnapshot;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class SofaScoreMasterDataProvider {
  private static final int MAX_EVENT_PAGES_PER_WINDOW = 500;

  private final SofaScoreClient client;
  private final SofaScoreMasterDataMapper mapper;
  private final SofaScoreStandingMapper standingMapper;

  public SofaScoreMasterDataProvider(
      SofaScoreClient client,
      SofaScoreMasterDataMapper mapper,
      SofaScoreStandingMapper standingMapper) {
    this.client = client;
    this.mapper = mapper;
    this.standingMapper = standingMapper;
  }

  public List<SofaScoreLeagueSnapshot> fetchLeagues(List<Long> selectedTournamentIds) {
    SofaScoreLeagueCatalogue catalogue = client.fetchLeagueCatalogue(selectedTournamentIds);
    return catalogue.tournaments().stream()
        .map(
            tournament ->
                mapper.toLeagueSnapshot(
                    tournament,
                    catalogue.seasonsByTournamentId().getOrDefault(tournament.id(), List.of())))
        .filter(java.util.Objects::nonNull)
        .toList();
  }

  public List<SofaScoreSeasonSnapshot> fetchSeasons(long tournamentId) {
    if (tournamentId <= 0) {
      throw new IllegalArgumentException("tournamentId must be positive");
    }
    return mapSeasons(client.fetchSeasons(tournamentId));
  }

  public List<SofaScoreSeasonSnapshot> fetchSeasons(
      long tournamentId, String categorySlug, String tournamentSlug) {
    if (tournamentId <= 0) {
      throw new IllegalArgumentException("tournamentId must be positive");
    }
    return mapSeasons(client.fetchSeasons(tournamentId, categorySlug, tournamentSlug));
  }

  private List<SofaScoreSeasonSnapshot> mapSeasons(List<SofaScoreDtos.Season> seasons) {
    return seasons.stream()
        .map(mapper::toSeasonSnapshot)
        .filter(java.util.Objects::nonNull)
        .toList();
  }

  public List<SofaScoreStandingSnapshot> fetchStandings(
      long tournamentId, long seasonId, String categorySlug, String tournamentSlug) {
    return standingMapper.toSnapshots(
        client.fetchStandings(tournamentId, seasonId, categorySlug, tournamentSlug));
  }

  public List<SofaScoreTeamSnapshot> fetchTeams(
      long tournamentId, long seasonId, String categorySlug, String tournamentSlug) {
    Map<String, SofaScoreTeamSnapshot> teams = new LinkedHashMap<>();
    List<SofaScoreDtos.StandingGroup> groups =
        client.fetchStandings(tournamentId, seasonId, categorySlug, tournamentSlug);
    if (groups != null) {
      for (SofaScoreDtos.StandingGroup group : groups) {
        if (group == null || group.rows() == null) continue;
        for (SofaScoreDtos.StandingRow row : group.rows()) {
          SofaScoreTeamSnapshot team = row == null ? null : mapper.toTeamSnapshot(row.team());
          addTeam(teams, team);
        }
      }
    }

    // Some competitions (for example, cup formats) do not expose standings.
    // In that case discover teams from event participants so match ingestion can map both sides.
    if (teams.isEmpty()) {
      fetchTeamsFromEvents(tournamentId, seasonId, categorySlug, tournamentSlug, teams);
    }
    return List.copyOf(teams.values());
  }

  public List<SofaScorePlayerSnapshot> fetchTeamPlayers(long teamId) {
    if (teamId <= 0) throw new IllegalArgumentException("teamId must be positive");
    SofaScoreDtos.TeamPlayersResponse response = client.fetchTeamPlayers(teamId);
    Map<String, SofaScorePlayerSnapshot> players = new LinkedHashMap<>();
    if (response != null && response.players() != null) {
      for (SofaScoreDtos.TeamPlayer item : response.players()) {
        SofaScorePlayerSnapshot player =
            mapper.toPlayerSnapshot(item == null ? null : item.player());
        if (player != null) players.putIfAbsent(player.externalId(), player);
      }
    }
    return List.copyOf(players.values());
  }

  private void fetchTeamsFromEvents(
      long tournamentId,
      long seasonId,
      String categorySlug,
      String tournamentSlug,
      Map<String, SofaScoreTeamSnapshot> teams) {
    for (SofaScoreEventWindow window : SofaScoreEventWindow.values()) {
      boolean exhausted = false;
      for (int page = 0; page < MAX_EVENT_PAGES_PER_WINDOW; page++) {
        List<SofaScoreDtos.Event> events =
            client.fetchEvents(
                tournamentId, seasonId, categorySlug, tournamentSlug, window, page);
        if (events == null || events.isEmpty()) {
          exhausted = true;
          break;
        }
        for (SofaScoreDtos.Event event : events) {
          if (event == null) continue;
          addTeam(teams, mapper.toTeamSnapshot(event.homeTeam()));
          addTeam(teams, mapper.toTeamSnapshot(event.awayTeam()));
        }
      }
      if (!exhausted) {
        throw new IllegalStateException(
            "SofaScore team discovery reached the "
                + MAX_EVENT_PAGES_PER_WINDOW
                + "-page safety limit for "
                + window.pathSegment()
                + " events");
      }
    }
  }

  private void addTeam(
      Map<String, SofaScoreTeamSnapshot> teams, SofaScoreTeamSnapshot team) {
    if (team != null && team.externalId() != null && !team.externalId().isBlank()) {
      teams.putIfAbsent(team.externalId(), team);
    }
  }
}
