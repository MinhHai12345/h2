package com.h2football.module.provider.sofascore.mapper;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import com.h2football.module.provider.sofascore.model.SofaScoreLeagueSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreSeasonSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreTeamSnapshot;
import com.h2football.module.provider.standardization.ProviderDataStandardizer;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class SofaScoreMasterDataMapper {
  private static final Pattern YEAR =
      Pattern.compile("(?<!\\d)((?:19|20)\\d{2}|\\d{2})(?!\\d)");

  public SofaScoreLeagueSnapshot toLeagueSnapshot(
      SofaScoreDtos.Tournament tournament, List<SofaScoreDtos.Season> sourceSeasons) {
    if (tournament == null
        || tournament.id() == null
        || tournament.name() == null
        || tournament.name().isBlank()) return null;
    List<SofaScoreSeasonSnapshot> seasons = new ArrayList<>();
    if (sourceSeasons != null) {
      for (SofaScoreDtos.Season season : sourceSeasons) {
        SofaScoreSeasonSnapshot mapped = toSeasonSnapshot(season);
        if (mapped != null) seasons.add(mapped);
      }
    }
    return new SofaScoreLeagueSnapshot(
        tournament.id().toString(),
        ProviderDataStandardizer.leagueName(tournament.name()),
        clean(tournament.slug()),
        tournament.category() == null ? null : clean(tournament.category().slug()),
        "https://img.sofascore.com/api/v1/unique-tournament/" + tournament.id() + "/image",
        seasons);
  }

  public SofaScoreSeasonSnapshot toSeasonSnapshot(SofaScoreDtos.Season season) {
    if (season == null || season.id() == null) return null;
    String year = canonicalStartYear(season.year());
    if (year == null) year = canonicalStartYear(season.name());
    if (year == null) return null;
    return new SofaScoreSeasonSnapshot(
        season.id().toString(),
        year,
        season.name() == null || season.name().isBlank() ? year : clean(season.name()),
        season.current());
  }

  public com.h2football.module.provider.sofascore.model.SofaScorePlayerSnapshot toPlayerSnapshot(
      SofaScoreDtos.PlayerProfile player) {
    if (player == null || player.id() == null || player.id() <= 0
        || player.name() == null || player.name().isBlank()) return null;
    return new com.h2football.module.provider.sofascore.model.SofaScorePlayerSnapshot(
        player.id().toString(), player.name().trim(), player.shortName(), player.slug(), player.position());
  }

  public SofaScoreTeamSnapshot toTeamSnapshot(SofaScoreDtos.Team team) {
    if (team == null
        || team.id() == null
        || team.id() <= 0
        || team.name() == null
        || team.name().isBlank())
      return null;
    return new SofaScoreTeamSnapshot(
        team.id().toString(),
        ProviderDataStandardizer.teamName(team.name()),
        clean(team.shortName()),
        clean(team.slug()),
        "https://img.sofascore.com/api/v1/team/" + team.id() + "/image");
  }

  public static String canonicalStartYear(String label) {
    if (label == null || label.isBlank()) return null;
    Matcher matcher = YEAR.matcher(label);
    if (!matcher.find()) return null;
    String year = matcher.group(1);
    if (year.length() == 4) return year;
    int shortYear = Integer.parseInt(year);
    return String.valueOf(shortYear <= 49 ? 2000 + shortYear : 1900 + shortYear);
  }

  private static String clean(String value) {
    return value == null ? null : value.trim().replaceAll("\\s+", " ");
  }
}
