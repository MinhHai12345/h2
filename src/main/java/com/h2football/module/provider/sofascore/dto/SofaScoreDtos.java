package com.h2football.module.provider.sofascore.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.List;

public final class SofaScoreDtos {
  private SofaScoreDtos() {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record TournamentCatalogue(
      @JsonProperty("uniqueTournaments") List<Tournament> uniqueTournaments) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Tournament(Long id, String name, String slug, Category category) {
    public Tournament(Long id, String name, String slug) {
      this(id, name, slug, null);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Category(String slug) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record SeasonsResponse(@JsonProperty("seasons") List<Season> seasons) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Season(
      Long id, String name, String year, @JsonProperty("isCurrent") boolean current) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record StandingsResponse(@JsonProperty("standings") List<StandingGroup> standings) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record StandingGroup(Long id, String type, String name, List<StandingRow> rows) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record StandingRow(
      Integer position,
      Team team,
      Integer matches,
      Integer wins,
      Integer draws,
      Integer losses,
      @JsonProperty("scoresFor") Integer scoresFor,
      @JsonProperty("scoresAgainst") Integer scoresAgainst,
      Integer points,
      Promotion promotion) {
    public StandingRow(Team team) {
      this(null, team, null, null, null, null, null, null, null, null);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Promotion(String text, Long id) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Team(Long id, String name, String slug, String shortName) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record EventsResponse(
      List<Event> events, @JsonProperty("hasNextPage") Boolean hasNextPage) {
    public EventsResponse(List<Event> events) {
      this(events, false);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record TournamentRoundsResponse(
      List<TournamentRound> rounds, @JsonProperty("currentRound") TournamentRound currentRound) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Event(
      Long id,
      Long startTimestamp,
      Team homeTeam,
      Team awayTeam,
      EventStatus status,
      Score homeScore,
      Score awayScore,
      RoundInfo roundInfo,
      Venue venue,
      Referee referee,
      Integer attendance,
      @JsonProperty("neutralGround") Boolean neutralGround,
      TournamentRound tournamentRound,
      String customId,
      String slug,
      Integer winnerCode) {
    public Event(
        Long id,
        Long startTimestamp,
        Team homeTeam,
        Team awayTeam,
        EventStatus status,
        Score homeScore,
        Score awayScore,
        RoundInfo roundInfo) {
      this(
          id,
          startTimestamp,
          homeTeam,
          awayTeam,
          status,
          homeScore,
          awayScore,
          roundInfo,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null);
    }

    public Event(
        Long id,
        Long startTimestamp,
        Team homeTeam,
        Team awayTeam,
        EventStatus status,
        Score homeScore,
        Score awayScore,
        RoundInfo roundInfo,
        Venue venue,
        Referee referee,
        Integer attendance,
        Boolean neutralGround,
        TournamentRound tournamentRound) {
      this(
          id,
          startTimestamp,
          homeTeam,
          awayTeam,
          status,
          homeScore,
          awayScore,
          roundInfo,
          venue,
          referee,
          attendance,
          neutralGround,
          tournamentRound,
          null,
          null,
          null);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record EventStatus(Integer code, String description, String type) {
    public EventStatus(String code, String description, String type) {
      this(parseCode(code), description, type);
    }

    private static Integer parseCode(String code) {
      if (code == null || code.isBlank()) return null;
      try {
        return Integer.valueOf(code);
      } catch (NumberFormatException ignored) {
        return null;
      }
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Score(
      Integer current,
      Integer display,
      Integer period1,
      Integer period2,
      Integer normaltime,
      Integer overtime,
      Integer penalties) {
    public Score(Integer current, Integer display) {
      this(current, display, null, null, null, null, null);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record RoundInfo(Integer round) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Venue(Long id, String name, City city) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record City(String name) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Referee(Long id, String name) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record TournamentRound(Integer round, String name, String slug, String prefix) {
    public TournamentRound(Integer round, String name, String slug) {
      this(round, name, slug, null);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record EventStatisticsResponse(
      @JsonProperty("statistics") List<StatisticPeriod> statistics) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record StatisticPeriod(String period, List<StatisticGroup> groups) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record StatisticGroup(
      @JsonProperty("groupName") String groupName,
      @JsonProperty("statisticsItems") List<StatisticItem> statisticsItems) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record StatisticItem(
      String name,
      String key,
      String home,
      String away,
      BigDecimal homeValue,
      BigDecimal awayValue) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record EventLineupsResponse(Boolean confirmed, TeamLineup home, TeamLineup away) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record TeamLineup(
      String formation,
      List<LineupPlayer> players,
      @JsonProperty("missingPlayers") List<MissingPlayer> missingPlayers) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record LineupPlayer(
      PlayerProfile player,
      String position,
      String shirtNumber,
      String jerseyNumber,
      Boolean substitute,
      Boolean captain,
      JsonNode statistics) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record MissingPlayer(PlayerProfile player, String reason) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record PlayerProfile(
      Long id,
      String name,
      String shortName,
      String slug,
      String position,
      String jerseyNumber,
      String firstName,
      String lastName,
      Long dateOfBirthTimestamp,
      Integer height,
      Integer weight,
      String preferredFoot,
      Country country) {
    public PlayerProfile(
        Long id, String name, String shortName, String slug, String position, String jerseyNumber) {
      this(
          id,
          name,
          shortName,
          slug,
          position,
          jerseyNumber,
          null,
          null,
          null,
          null,
          null,
          null,
          null);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Country(String alpha2, String name) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record TeamPlayersResponse(List<TeamPlayer> players) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record TeamPlayer(PlayerProfile player) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record EventIncidentsResponse(List<Incident> incidents) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Incident(
      Long id,
      Integer time,
      Integer addedTime,
      Boolean isHome,
      String text,
      String reason,
      Integer homeScore,
      Integer awayScore,
      String incidentType,
      String incidentClass,
      Boolean rescinded,
      PlayerProfile player,
      PlayerProfile assist1,
      PlayerProfile playerIn,
      PlayerProfile playerOut) {}
}
