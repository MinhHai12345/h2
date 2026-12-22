package com.h2football.module.workflow.application;

import com.h2football.module.identity.domain.model.Provider;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Finds finished matches whose provider data is incomplete for downstream analytics. Each missing
 * stream produces a separate gap so remediation can target only that stream.
 */
@Service
@Transactional(readOnly = true)
public class SeasonDataCoverageService {
  private static final String GAP_FROM =
      """
      FROM matches match_record
      WHERE match_record.season_id = ?
        AND match_record.status = 'FINISHED'
      """;

  private static final String COUNT_SQL =
      """
      SELECT COUNT(*)
      FROM (
        SELECT match_record.id
        """
          + GAP_FROM
          + """
          AND NOT EXISTS (
            SELECT 1 FROM match_statistics statistic
            WHERE statistic.match_id = match_record.id
              AND statistic.provider = ?
              AND statistic.period = 'ALL'
              AND statistic.statistic_key = 'expectedGoals'
              AND statistic.home_value IS NOT NULL
              AND statistic.away_value IS NOT NULL
          )
        UNION ALL
        SELECT match_record.id
        """
          + GAP_FROM
          + """
          AND NOT EXISTS (
            SELECT lineup.match_id
            FROM match_lineups lineup
            WHERE lineup.match_id = match_record.id
              AND lineup.provider = ?
              AND lineup.confirmed = TRUE
            GROUP BY lineup.match_id
            HAVING COUNT(DISTINCT lineup.team_id) = 2
          )
        UNION ALL
        SELECT match_record.id
        """
          + GAP_FROM
          + """
          AND NOT EXISTS (
            SELECT 1 FROM match_player_statistics statistic
            WHERE statistic.match_id = match_record.id
              AND statistic.provider = ?
          )
      ) coverage_gaps
      """;

  private static final String PAGE_SQL =
      """
      SELECT gap.match_id, gap.kickoff_at, gap.round_number, gap.home_team_id,
             gap.away_team_id, gap.home_score, gap.away_score, gap.missing_data_type
      FROM (
        SELECT match_record.id AS match_id, match_record.kickoff_at,
               match_record.round_number, match_record.home_team_id,
               match_record.away_team_id, match_record.home_score, match_record.away_score,
               'EXPECTED_GOALS' AS missing_data_type
        """
          + GAP_FROM
          + """
          AND NOT EXISTS (
            SELECT 1 FROM match_statistics statistic
            WHERE statistic.match_id = match_record.id
              AND statistic.provider = ?
              AND statistic.period = 'ALL'
              AND statistic.statistic_key = 'expectedGoals'
              AND statistic.home_value IS NOT NULL
              AND statistic.away_value IS NOT NULL
          )
        UNION ALL
        SELECT match_record.id, match_record.kickoff_at, match_record.round_number,
               match_record.home_team_id, match_record.away_team_id,
               match_record.home_score, match_record.away_score, 'CONFIRMED_LINEUP'
        """
          + GAP_FROM
          + """
          AND NOT EXISTS (
            SELECT lineup.match_id
            FROM match_lineups lineup
            WHERE lineup.match_id = match_record.id
              AND lineup.provider = ?
              AND lineup.confirmed = TRUE
            GROUP BY lineup.match_id
            HAVING COUNT(DISTINCT lineup.team_id) = 2
          )
        UNION ALL
        SELECT match_record.id, match_record.kickoff_at, match_record.round_number,
               match_record.home_team_id, match_record.away_team_id,
               match_record.home_score, match_record.away_score, 'PLAYER_STATISTICS'
        """
          + GAP_FROM
          + """
          AND NOT EXISTS (
            SELECT 1 FROM match_player_statistics statistic
            WHERE statistic.match_id = match_record.id
              AND statistic.provider = ?
          )
      ) gap
      ORDER BY gap.kickoff_at DESC, gap.match_id DESC, gap.missing_data_type
      LIMIT ? OFFSET ?
      """;

  private static final RowMapper<CoverageGap> GAP_ROW_MAPPER =
      (result, row) ->
          new CoverageGap(
              result.getLong("match_id"),
              result.getTimestamp("kickoff_at").toInstant(),
              (Integer) result.getObject("round_number"),
              result.getLong("home_team_id"),
              result.getLong("away_team_id"),
              (Integer) result.getObject("home_score"),
              (Integer) result.getObject("away_score"),
              MissingDataType.valueOf(result.getString("missing_data_type")));

  private final JdbcTemplate jdbcTemplate;

  public SeasonDataCoverageService(JdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  public CoverageGapPage inspect(Long seasonId, Provider provider, int limit, int offset) {
    if (seasonId == null || seasonId <= 0 || provider == null) {
      throw new IllegalArgumentException("Positive seasonId and provider are required");
    }
    if (limit < 1 || limit > 200) {
      throw new IllegalArgumentException("limit must be between 1 and 200");
    }
    if (offset < 0) {
      throw new IllegalArgumentException("offset must not be negative");
    }

    Integer totalResult =
        jdbcTemplate.queryForObject(
            COUNT_SQL,
            Integer.class,
            seasonId,
            provider.name(),
            seasonId,
            provider.name(),
            seasonId,
            provider.name());
    int total = totalResult == null ? 0 : totalResult;
    List<CoverageGap> gaps =
        jdbcTemplate.query(
            PAGE_SQL,
            GAP_ROW_MAPPER,
            seasonId,
            provider.name(),
            seasonId,
            provider.name(),
            seasonId,
            provider.name(),
            limit,
            offset);
    return new CoverageGapPage(
        seasonId, provider, total, limit, offset, offset + gaps.size() < total, gaps);
  }

  public enum MissingDataType {
    EXPECTED_GOALS,
    CONFIRMED_LINEUP,
    PLAYER_STATISTICS
  }

  public record CoverageGap(
      Long matchId,
      Instant kickoffAt,
      Integer round,
      Long homeTeamId,
      Long awayTeamId,
      Integer homeScore,
      Integer awayScore,
      MissingDataType missingDataType) {}

  public record CoverageGapPage(
      Long seasonId,
      Provider provider,
      int totalGaps,
      int limit,
      int offset,
      boolean hasMore,
      List<CoverageGap> gaps) {}
}
