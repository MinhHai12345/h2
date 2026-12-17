package com.h2football.module.workflow.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.ingestion.application.SofaScoreMatchLineupIngestionService;
import com.h2football.module.ingestion.application.SofaScoreMatchStatisticsIngestionService;
import com.h2football.module.ingestion.application.SofaScorePlayerMatchStatisticsIngestionService;
import com.h2football.module.match.domain.model.Match;
import com.h2football.module.match.domain.model.MatchStatus;
import com.h2football.module.match.domain.repository.MatchRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Reprocesses only explicitly selected missing data streams for finished matches.
 * Each stream is isolated so one provider failure does not prevent other repairs.
 */
@Service
public class SeasonDataGapRemediationService {
  private static final Logger log = LoggerFactory.getLogger(SeasonDataGapRemediationService.class);
  private static final int MAX_MATCHES_PER_REQUEST = 50;

  private final MatchRepository matches;
  private final ExternalIdentityService identities;
  private final SofaScoreMatchStatisticsIngestionService statistics;
  private final SofaScoreMatchLineupIngestionService lineups;
  private final SofaScorePlayerMatchStatisticsIngestionService playerStatistics;

  public SeasonDataGapRemediationService(
      MatchRepository matches,
      ExternalIdentityService identities,
      SofaScoreMatchStatisticsIngestionService statistics,
      SofaScoreMatchLineupIngestionService lineups,
      SofaScorePlayerMatchStatisticsIngestionService playerStatistics) {
    this.matches = matches;
    this.identities = identities;
    this.statistics = statistics;
    this.lineups = lineups;
    this.playerStatistics = playerStatistics;
  }

  public RemediationBatchResult remediate(
      Long seasonId, List<Long> matchIds, List<DataStream> streams) {
    validate(seasonId, matchIds, streams);
    List<Long> distinctMatchIds = List.copyOf(new LinkedHashSet<>(matchIds));
    List<DataStream> selectedStreams = List.copyOf(streams);
    List<MatchIdentity> targets = new ArrayList<>();
    List<RemediationResult> results = new ArrayList<>();

    // Validate the complete request before making any provider calls.
    for (Long matchId : distinctMatchIds) {
      Match match =
          matches
              .findById(matchId)
              .orElseThrow(() -> new IllegalArgumentException("Unknown match " + matchId));
      if (!match.getSeason().getId().equals(seasonId)) {
        throw new IllegalArgumentException(
            "Match " + matchId + " does not belong to season " + seasonId);
      }
      if (match.getStatus() != MatchStatus.FINISHED) {
        throw new IllegalArgumentException("Only finished matches can be remediated: " + matchId);
      }
      String externalId =
          identities
              .findExternalId(ResourceType.MATCH, Provider.SOFASCORE, matchId)
              .orElseThrow(
                  () ->
                      new IllegalStateException(
                          "SofaScore event mapping is missing for match " + matchId));
      targets.add(new MatchIdentity(matchId, externalId));
    }

    for (MatchIdentity target : targets) {
      for (DataStream stream : selectedStreams) {
        results.add(remediateStream(target.matchId(), target.externalId(), stream));
      }
    }

    long succeeded =\n        results.stream()\n            .filter(item -> item.status() == RemediationStatus.SUCCEEDED)\n            .count();
    long failed = results.size() - succeeded;
    return new RemediationBatchResult(
        seasonId,\n        distinctMatchIds.size(),\n        results.size(),\n        (int) succeeded,\n        (int) failed,\n        List.copyOf(results));
  }

  private RemediationResult remediateStream(Long matchId, String externalId, DataStream stream) {
    try {
      switch (stream) {
        case EXPECTED_GOALS -> statistics.sync(parseExternalId(externalId));
        case CONFIRMED_LINEUP -> lineups.sync(parseExternalId(externalId));
        case PLAYER_STATISTICS -> playerStatistics.sync(parseExternalId(externalId));
      }
      return new RemediationResult(matchId, stream, RemediationStatus.SUCCEEDED, null);
    } catch (RuntimeException exception) {
      log.warn(
          "Season data remediation failed: matchId={}, stream={}", matchId, stream, exception);
      return new RemediationResult(
          matchId, stream, RemediationStatus.FAILED, safeMessage(exception));
    }
  }

  private long parseExternalId(String externalId) {
    try {
      long value = Long.parseLong(externalId);
      if (value <= 0) throw new NumberFormatException("not positive");
      return value;
    } catch (NumberFormatException exception) {
      throw new IllegalStateException("SofaScore event mapping is not a positive numeric ID");
    }
  }

  private String safeMessage(RuntimeException exception) {
    String message = exception.getMessage();
    if (message == null || message.isBlank()) return exception.getClass().getSimpleName();
    return message.substring(0, Math.min(500, message.length()));
  }

  private void validate(Long seasonId, List<Long> matchIds, List<DataStream> streams) {
    if (seasonId == null || seasonId <= 0) {
      throw new IllegalArgumentException("seasonId must be positive");
    }
    if (matchIds == null || matchIds.isEmpty() || matchIds.size() > MAX_MATCHES_PER_REQUEST) {
      throw new IllegalArgumentException("matchIds must contain between 1 and 50 entries");
    }
    if (matchIds.stream().anyMatch(id -> id == null || id <= 0)) {
      throw new IllegalArgumentException("All match IDs must be positive");
    }
    if (\n        streams == null\n            || streams.isEmpty()\n            || streams.stream().anyMatch(java.util.Objects::isNull)) {
      throw new IllegalArgumentException("At least one valid data stream is required");
    }
    if (new LinkedHashSet<>(streams).size() != streams.size()) {
      throw new IllegalArgumentException("Data streams must not contain duplicates");
    }
  }

  private record MatchIdentity(Long matchId, String externalId) {}\n\n  public enum DataStream {
    EXPECTED_GOALS,
    CONFIRMED_LINEUP,
    PLAYER_STATISTICS
  }

  public enum RemediationStatus {
    SUCCEEDED,
    FAILED
  }

  public record RemediationResult(
      Long matchId, DataStream stream, RemediationStatus status, String error) {}

  public record RemediationBatchResult(
      Long seasonId,
      int matchesRequested,
      int streamTasks,
      int succeeded,
      int failed,
      List<RemediationResult> results) {}
}
