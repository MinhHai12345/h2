package com.h2football.module.ingestion.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.masterdata.domain.repository.TeamRepository;
import com.h2football.module.match.application.MatchStatisticsApplicationService;
import com.h2football.module.match.application.MatchStatisticsApplicationService.StatisticInput;
import com.h2football.module.match.domain.model.Match;
import com.h2football.module.match.domain.model.MatchStatus;
import com.h2football.module.match.domain.repository.MatchRepository;
import com.h2football.module.provider.MultiProviderSeasonDataClient.ProviderMatchRecord;
import com.h2football.module.provider.standardization.ProviderDataStandardizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProviderSeasonPersistenceService {
  private static final Duration MATCH_IDENTITY_TOLERANCE = Duration.ofHours(36);

  private final SeasonRepository seasons;
  private final TeamRepository teams;
  private final MatchRepository matches;
  private final ExternalIdentityService identities;
  private final MatchStatisticsApplicationService statistics;

  public ProviderSeasonPersistenceService(
      SeasonRepository seasons,
      TeamRepository teams,
      MatchRepository matches,
      ExternalIdentityService identities,
      MatchStatisticsApplicationService statistics) {
    this.seasons = seasons;
    this.teams = teams;
    this.matches = matches;
    this.identities = identities;
    this.statistics = statistics;
  }

  @Transactional
  public ProviderSeasonSyncResult persist(
      Provider provider, long seasonId, List<ProviderMatchRecord> records) {
    Season season =
        seasons
            .findLockedById(seasonId)
            .orElseThrow(
                () -> new IllegalArgumentException("Unknown canonical season " + seasonId));
    List<ProviderMatchRecord> safeRecords = records == null ? List.of() : records;
    if (safeRecords.isEmpty()) {
      return new ProviderSeasonSyncResult(provider, seasonId, 0, 0, 0, 0, 0);
    }

    List<Team> knownTeams = new ArrayList<>(teams.findAll());
    List<Match> canonicalMatches =
        new ArrayList<>(matches.findAllBySeasonIdOrderByKickoffAtAsc(seasonId));
    int created = 0;
    int updated = 0;
    int linked = 0;
    int skipped = 0;
    Set<String> processedExternalMatchIds = new HashSet<>();

    for (ProviderMatchRecord record : safeRecords) {
      if (record == null
          || record.kickoffAt() == null
          || record.kickoffAt().equals(java.time.Instant.EPOCH)
          || record.externalMatchId() == null
          || record.externalMatchId().isBlank()
          || record.homeTeamName() == null
          || record.awayTeamName() == null) {
        skipped++;
        continue;
      }
      if (!processedExternalMatchIds.add(record.externalMatchId().trim())) {
        skipped++;
        continue;
      }

      Team home =
          resolveTeam(provider, record.homeTeamExternalId(), record.homeTeamName(), knownTeams);
      Team away =
          resolveTeam(provider, record.awayTeamExternalId(), record.awayTeamName(), knownTeams);
      if (home.getId().equals(away.getId())) {
        skipped++;
        continue;
      }

      var providerMatchIdentity =
          identities.findCanonicalId(ResourceType.MATCH, provider, record.externalMatchId());
      Match match =
          providerMatchIdentity
              .map(
                  canonicalId ->
                      matches
                          .findById(canonicalId)
                          .orElseThrow(
                              () ->
                                  new IllegalStateException(
                                      "External match identity points to missing canonical match "
                                          + canonicalId)))
              .orElse(null);
      if (match != null && !match.getSeason().getId().equals(seasonId)) {
        throw new IllegalStateException(
            "Provider match identity is already assigned to another canonical season: "
                + record.externalMatchId());
      }
      boolean linkedFromAnotherProvider = false;

      if (match == null) {
        List<Match> candidates =
            canonicalMatches.stream()
                .filter(candidate -> candidate.getHomeTeam().getId().equals(home.getId()))
                .filter(candidate -> candidate.getAwayTeam().getId().equals(away.getId()))
                .filter(
                    candidate ->
                        Duration.between(record.kickoffAt(), candidate.getKickoffAt())
                                .abs()
                                .compareTo(MATCH_IDENTITY_TOLERANCE)
                            <= 0)
                .toList();
        if (candidates.size() > 1) {
          throw new IllegalStateException(
              "Ambiguous canonical match identity for provider "
                  + provider
                  + ", externalMatchId="
                  + record.externalMatchId());
        }
        if (candidates.size() == 1) {
          match = candidates.get(0);
          linkedFromAnotherProvider = true;
          identities.registerWithinCurrentTransaction(
              ResourceType.MATCH, provider, record.externalMatchId(), match.getId());
          linked++;
        }
      }

      MatchStatus status = mapStatus(record.status());
      if (match == null) {
        match =
            matches.save(
                new Match(
                    season,
                    home,
                    away,
                    record.kickoffAt(),
                    status,
                    null,
                    null,
                    null,
                    null,
                    null,
                    parseRoundNumber(record.roundName()),
                    record.homeScore(),
                    record.awayScore(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null));
        identities.registerWithinCurrentTransaction(
            ResourceType.MATCH, provider, record.externalMatchId(), match.getId());
        canonicalMatches.add(match);
        created++;
      } else {
        Integer homeScore =
            linkedFromAnotherProvider && match.getHomeScore() != null ? null : record.homeScore();
        Integer awayScore =
            linkedFromAnotherProvider && match.getAwayScore() != null ? null : record.awayScore();
        MatchStatus effectiveStatus =
            linkedFromAnotherProvider && match.getStatus() == MatchStatus.FINISHED
                ? MatchStatus.FINISHED
                : status;
        match.updateSnapshot(
            record.kickoffAt(),
            effectiveStatus,
            null,
            null,
            null,
            null,
            null,
            parseRoundNumber(record.roundName()),
            homeScore,
            awayScore,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null);
        updated++;
      }
      persistExpectedGoals(match, provider, record);
    }

    return new ProviderSeasonSyncResult(
        provider, seasonId, safeRecords.size(), created, updated, linked, skipped);
  }

  private static Integer parseRoundNumber(String sourceRound) {
    if (sourceRound == null || sourceRound.isBlank()) return null;
    java.util.regex.Matcher matcher =
        java.util.regex.Pattern.compile("(?:^|\\D)(\\d+)(?:\\D|$)").matcher(sourceRound.trim());
    if (!matcher.find()) return null;
    try {
      return Integer.valueOf(matcher.group(1));
    } catch (NumberFormatException ignored) {
      return null;
    }
  }

  private void persistExpectedGoals(Match match, Provider provider, ProviderMatchRecord record) {
    if (record.homeExpectedGoals() == null || record.awayExpectedGoals() == null) return;
    statistics.replaceFromProvider(
        match.getId(),
        provider,
        List.of(
            new StatisticInput(
                "ALL",
                "Expected Goals",
                "expectedGoals",
                "Expected Goals",
                record.homeExpectedGoals().toPlainString(),
                record.awayExpectedGoals().toPlainString(),
                record.homeExpectedGoals(),
                record.awayExpectedGoals())));
  }

  private Team resolveTeam(
      Provider provider, String externalId, String sourceName, List<Team> knownTeams) {
    String normalizedExternalId =
        externalId == null || externalId.isBlank()
            ? ProviderDataStandardizer.teamMatchKey(sourceName)
            : externalId.trim();
    var mapped = identities.findCanonicalId(ResourceType.TEAM, provider, normalizedExternalId);
    if (mapped.isPresent()) {
      return teams
          .findById(mapped.get())
          .orElseThrow(
              () ->
                  new IllegalStateException(
                      "External team identity points to missing canonical team " + mapped.get()));
    }

    String canonicalName = ProviderDataStandardizer.teamName(sourceName);
    String normalizedName = ProviderDataStandardizer.teamMatchKey(canonicalName);
    List<Team> candidates =
        knownTeams.stream()
            .filter(
                team ->
                    ProviderDataStandardizer.teamMatchKey(team.getName()).equals(normalizedName))
            .toList();
    if (candidates.size() > 1) {
      throw new IllegalStateException(
          "Ambiguous team identity for provider " + provider + ": " + sourceName);
    }
    Team canonical = candidates.isEmpty() ? teams.save(new Team(canonicalName)) : candidates.get(0);
    if (candidates.isEmpty()) knownTeams.add(canonical);
    identities.registerWithinCurrentTransaction(
        ResourceType.TEAM, provider, normalizedExternalId, canonical.getId());
    return canonical;
  }

  private static MatchStatus mapStatus(String sourceStatus) {
    if (sourceStatus == null) return MatchStatus.UNKNOWN;
    return switch (sourceStatus.trim().toUpperCase(Locale.ROOT)) {
      case "FINISHED", "AWARDED" -> MatchStatus.FINISHED;
      case "IN_PLAY", "LIVE", "PAUSED", "HALF_TIME", "1H", "2H" -> MatchStatus.IN_PROGRESS;
      case "POSTPONED" -> MatchStatus.POSTPONED;
      case "CANCELLED", "CANCELED" -> MatchStatus.CANCELED;
      case "SUSPENDED" -> MatchStatus.SUSPENDED;
      case "ABANDONED" -> MatchStatus.ABANDONED;
      case "SCHEDULED", "TIMED", "NOT_STARTED", "NS" -> MatchStatus.NOT_STARTED;
      default -> MatchStatus.UNKNOWN;
    };
  }

  public record ProviderSeasonSyncResult(
      Provider provider,
      long seasonId,
      int discovered,
      int created,
      int updated,
      int linkedToExistingMatches,
      int skipped) {}
}
