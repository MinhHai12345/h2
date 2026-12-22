package com.h2football.module.analytics.application;

import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.match.domain.model.Match;
import com.h2football.module.match.domain.model.MatchStatus;
import com.h2football.module.match.domain.repository.MatchExpectedGoalsCoverageProjection;
import com.h2football.module.match.domain.repository.MatchRepository;
import com.h2football.module.match.domain.repository.MatchStatisticRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SeasonMatchStatisticsCoverageApplicationService {
  private static final String ALL_PERIOD = "ALL";
  private static final String EXPECTED_GOALS_KEY = "expectedGoals";

  private final SeasonRepository seasons;
  private final MatchRepository matches;
  private final MatchStatisticRepository statistics;

  public SeasonMatchStatisticsCoverageApplicationService(
      SeasonRepository seasons, MatchRepository matches, MatchStatisticRepository statistics) {
    this.seasons = seasons;
    this.matches = matches;
    this.statistics = statistics;
  }

  public SeasonStatisticsCoverage assess(Long seasonId, Provider provider) {
    if (seasonId == null || seasonId <= 0 || provider == null) {
      throw new IllegalArgumentException("Positive seasonId and provider are required");
    }
    if (!seasons.existsById(seasonId)) {
      throw new IllegalArgumentException("Unknown season " + seasonId);
    }

    List<Match> finished =
        matches.findAllBySeasonIdOrderByKickoffAtAsc(seasonId).stream()
            .filter(match -> match.getStatus() == MatchStatus.FINISHED)
            .toList();
    List<Match> eligible =
        finished.stream()
            .filter(match -> match.getHomeScore() != null && match.getAwayScore() != null)
            .toList();

    Set<Long> eligibleIds = new HashSet<>();
    eligible.forEach(match -> eligibleIds.add(match.getId()));

    Map<Long, MatchExpectedGoalsCoverageProjection> coverageByMatch = new HashMap<>();
    if (!eligibleIds.isEmpty()) {
      statistics
          .findExpectedGoalsCoverageByMatchIds(
              new ArrayList<>(eligibleIds), provider, ALL_PERIOD, EXPECTED_GOALS_KEY)
          .forEach(item -> coverageByMatch.put(item.getMatchId(), item));
    }

    int withAnyStatistics = coverageByMatch.size();
    int withBothExpectedGoals = 0;
    int missingHomeExpectedGoals = 0;
    int missingAwayExpectedGoals = 0;
    List<MatchStatisticsCoverage> incompleteMatches = new ArrayList<>();

    for (Match match : eligible) {
      MatchExpectedGoalsCoverageProjection row = coverageByMatch.get(match.getId());
      BigDecimal homeXg = row == null ? null : row.getHomeExpectedGoals();
      BigDecimal awayXg = row == null ? null : row.getAwayExpectedGoals();
      boolean missingHome = homeXg == null;
      boolean missingAway = awayXg == null;

      if (!missingHome && !missingAway) {
        withBothExpectedGoals++;
      } else {
        if (missingHome) missingHomeExpectedGoals++;
        if (missingAway) missingAwayExpectedGoals++;
        incompleteMatches.add(
            new MatchStatisticsCoverage(
                match.getId(),
                match.getHomeTeam().getName(),
                match.getAwayTeam().getName(),
                match.getKickoffAt(),
                row != null,
                missingHome,
                missingAway));
      }
    }

    return new SeasonStatisticsCoverage(
        seasonId,
        provider,
        finished.size(),
        eligible.size(),
        finished.size() - eligible.size(),
        withAnyStatistics,
        eligible.size() - withAnyStatistics,
        withBothExpectedGoals,
        missingHomeExpectedGoals,
        missingAwayExpectedGoals,
        incompleteMatches.size(),
        percentage(withAnyStatistics, eligible.size()),
        percentage(withBothExpectedGoals, eligible.size()),
        List.copyOf(incompleteMatches));
  }

  private BigDecimal percentage(int numerator, int denominator) {
    if (denominator == 0) {
      return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
    return BigDecimal.valueOf(numerator)
        .multiply(BigDecimal.valueOf(100))
        .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
  }

  public record SeasonStatisticsCoverage(
      Long seasonId,
      Provider provider,
      int finishedMatches,
      int eligibleFinishedMatches,
      int finishedMatchesMissingScores,
      int matchesWithAnyStatistics,
      int matchesWithoutStatistics,
      int matchesWithExpectedGoalsForBothTeams,
      int missingHomeExpectedGoals,
      int missingAwayExpectedGoals,
      int matchesMissingExpectedGoals,
      BigDecimal statisticsCoveragePercentage,
      BigDecimal expectedGoalsCoveragePercentage,
      List<MatchStatisticsCoverage> incompleteMatches) {}

  public record MatchStatisticsCoverage(
      Long matchId,
      String homeTeam,
      String awayTeam,
      Instant kickoffAt,
      boolean hasAnyStatistics,
      boolean missingHomeExpectedGoals,
      boolean missingAwayExpectedGoals) {}
}
