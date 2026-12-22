package com.h2football.module.ingestion.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.application.SeasonApplicationService;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.match.application.MatchApplicationService;
import com.h2football.module.match.domain.model.MatchStatus;
import com.h2football.module.provider.sofascore.SofaScoreMatchProvider;
import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import com.h2football.module.provider.sofascore.model.SofaScoreEventSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreEventWindow;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;

@Service
public class SofaScoreMatchIngestionService {
  private static final Provider PROVIDER = Provider.SOFASCORE;

  private final SofaScoreMatchProvider provider;
  private final SeasonApplicationService seasons;
  private final ExternalIdentityService identities;
  private final MatchApplicationService matches;

  public SofaScoreMatchIngestionService(
      SofaScoreMatchProvider provider,
      SeasonApplicationService seasons,
      ExternalIdentityService identities,
      MatchApplicationService matches) {
    this.provider = provider;
    this.seasons = seasons;
    this.identities = identities;
    this.matches = matches;
  }

  public <T> T withProviderSession(Supplier<T> action) {
    return provider.withSession(action);
  }

  public MatchSyncResult sync(
      long tournamentId,
      long sofaScoreSeasonId,
      long canonicalSeasonId,
      SofaScoreEventWindow window,
      int page) {
    if (window == null) throw new IllegalArgumentException("window must not be null");
    if (page < 0) throw new IllegalArgumentException("page must not be negative");
    ProviderContext context = resolveContext(tournamentId, sofaScoreSeasonId, canonicalSeasonId);
    List<SofaScoreEventSnapshot> events =
        provider.fetchEvents(
            tournamentId,
            sofaScoreSeasonId,
            context.categorySlug(),
            context.tournamentSlug(),
            window,
            page);
    return persistEvents(events, canonicalSeasonId);
  }

  public List<SofaScoreDtos.TournamentRound> fetchRounds(
      long tournamentId, long sofaScoreSeasonId, long canonicalSeasonId) {
    ProviderContext context = resolveContext(tournamentId, sofaScoreSeasonId, canonicalSeasonId);
    return provider.fetchRounds(
        tournamentId, sofaScoreSeasonId, context.categorySlug(), context.tournamentSlug());
  }

  public RoundMatchSyncResult syncByRound(
      long tournamentId,
      long sofaScoreSeasonId,
      long canonicalSeasonId,
      SofaScoreDtos.TournamentRound round,
      int page) {
    if (round == null || round.round() == null || round.round() <= 0) {
      throw new IllegalArgumentException("round must contain a positive round number");
    }
    if (page < 0) throw new IllegalArgumentException("page must not be negative");
    ProviderContext context = resolveContext(tournamentId, sofaScoreSeasonId, canonicalSeasonId);
    var pageResult =
        provider.fetchEventsByRound(
            tournamentId,
            sofaScoreSeasonId,
            context.categorySlug(),
            context.tournamentSlug(),
            round,
            page);
    return new RoundMatchSyncResult(
        persistEvents(pageResult.events(), canonicalSeasonId), pageResult.hasNextPage());
  }

  private ProviderContext resolveContext(
      long tournamentId, long sofaScoreSeasonId, long canonicalSeasonId) {
    if (tournamentId <= 0 || sofaScoreSeasonId <= 0 || canonicalSeasonId <= 0) {
      throw new IllegalArgumentException(
          "Tournament, SofaScore season and canonical season IDs must be positive");
    }
    Season canonicalSeason = seasons.get(canonicalSeasonId);
    var leagueIdentity =
        identities
            .findIdentityByExternalId(ResourceType.LEAGUE, PROVIDER, Long.toString(tournamentId))
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        "SofaScore tournament mapping not found; sync leagues before matches"));
    if (leagueIdentity.getCategorySlug() == null || leagueIdentity.getSlug() == null) {
      throw new IllegalStateException(
          "SofaScore league URL metadata is missing; sync league master data before matches");
    }
    Long canonicalLeagueId =
        identities
            .findCanonicalId(ResourceType.LEAGUE, PROVIDER, Long.toString(tournamentId))
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        "SofaScore tournament is not mapped; sync leagues before matches"));
    if (!canonicalSeason.getLeague().getId().equals(canonicalLeagueId)) {
      throw new IllegalArgumentException(
          "Canonical season does not belong to the selected SofaScore tournament");
    }
    identities.register(
        ResourceType.SEASON, PROVIDER, Long.toString(sofaScoreSeasonId), canonicalSeasonId);
    return new ProviderContext(leagueIdentity.getCategorySlug(), leagueIdentity.getSlug());
  }

  private MatchSyncResult persistEvents(
      List<SofaScoreEventSnapshot> events, long canonicalSeasonId) {
    List<String> warnings = new ArrayList<>();
    int created = 0;
    int updated = 0;
    int skipped = 0;
    List<Long> eventIds = new ArrayList<>();
    for (SofaScoreEventSnapshot event : events) {
      long eventId;
      try {
        eventId = Long.parseLong(event.externalId());
      } catch (NumberFormatException ignored) {
        warnings.add("Skipped invalid SofaScore event identifier: " + event.externalId());
        skipped++;
        continue;
      }
      Optional<Long> homeTeamId =
          identities.findCanonicalId(ResourceType.TEAM, PROVIDER, event.homeTeamExternalId());
      Optional<Long> awayTeamId =
          identities.findCanonicalId(ResourceType.TEAM, PROVIDER, event.awayTeamExternalId());
      if (homeTeamId.isEmpty() || awayTeamId.isEmpty()) {
        warnings.add(
            "Skipped SofaScore event "
                + event.externalId()
                + ": one or both teams are not mapped to canonical teams.");
        skipped++;
        continue;
      }
      boolean inserted =
          matches.upsertFromProvider(
              PROVIDER,
              event.externalId(),
              canonicalSeasonId,
              homeTeamId.get(),
              awayTeamId.get(),
              event.kickoffAt(),
              normalizeStatus(event.statusCode()),
              event.providerStatusCode(),
              event.providerStatusDescription(),
              event.winnerCode(),
              event.customId(),
              event.slug(),
              event.round(),
              event.homeScore(),
              event.awayScore(),
              event.homeHalfTimeScore(),
              event.awayHalfTimeScore(),
              event.homeSecondHalfScore(),
              event.awaySecondHalfScore(),
              event.homeNormalTimeScore(),
              event.awayNormalTimeScore(),
              event.homeExtraTimeScore(),
              event.awayExtraTimeScore(),
              event.homePenaltyScore(),
              event.awayPenaltyScore(),
              event.venueName(),
              event.venueCity(),
              event.refereeName(),
              event.attendance(),
              event.neutralVenue());
      eventIds.add(eventId);
      if (inserted) created++;
      else updated++;
    }
    return new MatchSyncResult(
        events.size(), created, updated, skipped, List.copyOf(eventIds), List.copyOf(warnings));
  }

  private MatchStatus normalizeStatus(String statusCode) {
    if (statusCode == null) return MatchStatus.UNKNOWN;
    return switch (statusCode.toLowerCase(Locale.ROOT)) {
      case "notstarted" -> MatchStatus.NOT_STARTED;
      case "inprogress" -> MatchStatus.IN_PROGRESS;
      case "finished", "afterextra", "afterpenalties" -> MatchStatus.FINISHED;
      case "postponed" -> MatchStatus.POSTPONED;
      case "canceled", "cancelled" -> MatchStatus.CANCELED;
      case "suspended" -> MatchStatus.SUSPENDED;
      case "abandoned" -> MatchStatus.ABANDONED;
      default -> MatchStatus.UNKNOWN;
    };
  }

  private record ProviderContext(String categorySlug, String tournamentSlug) {}

  public record RoundMatchSyncResult(MatchSyncResult result, boolean hasNextPage) {}

  public record MatchSyncResult(
      int discoveredEvents,
      int createdMatches,
      int updatedMatches,
      int skippedEvents,
      List<Long> eventIds,
      List<String> warnings) {}
}
