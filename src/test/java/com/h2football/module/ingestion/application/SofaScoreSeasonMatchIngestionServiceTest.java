package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SofaScoreSeasonMatchIngestionServiceTest {
  private SofaScoreMatchIngestionService matches;
  private SofaScoreSeasonMatchIngestionService service;

  @BeforeEach
  void setUp() {
    matches = mock(SofaScoreMatchIngestionService.class);
    when(matches.withProviderSession(any()))
        .thenAnswer(invocation -> ((Supplier<?>) invocation.getArgument(0)).get());
    service = new SofaScoreSeasonMatchIngestionService(matches);
  }

  @Test
  void syncTraversesEveryDiscoveredRoundAndDeduplicatesEvents() {
    var roundOne = new SofaScoreDtos.TournamentRound(1, "Round 1", null, null);
    var roundTwo = new SofaScoreDtos.TournamentRound(2, "Round 2", null, null);
    when(matches.fetchRounds(17L, 52186L, 900L)).thenReturn(List.of(roundOne, roundTwo));
    when(matches.syncByRound(17L, 52186L, 900L, roundOne, 0))
        .thenReturn(
            new SofaScoreMatchIngestionService.RoundMatchSyncResult(
                new SofaScoreMatchIngestionService.MatchSyncResult(
                    2, 2, 0, 0, List.of(1001L, 1002L), List.of()),
                false));
    when(matches.syncByRound(17L, 52186L, 900L, roundTwo, 0))
        .thenReturn(
            new SofaScoreMatchIngestionService.RoundMatchSyncResult(
                new SofaScoreMatchIngestionService.MatchSyncResult(
                    2, 1, 1, 0, List.of(1002L, 1003L), List.of()),
                false));

    var result = service.sync(17L, 52186L, 900L);

    assertThat(result.totalRounds()).isEqualTo(2);
    assertThat(result.discoveredEvents()).isEqualTo(4);
    assertThat(result.createdMatches()).isEqualTo(3);
    assertThat(result.updatedMatches()).isEqualTo(1);
    assertThat(result.uniqueEvents()).isEqualTo(3);
    assertThat(result.rounds()).hasSize(2);
    assertThat(result.complete()).isTrue();
  }

  @Test
  void paginatesRoundUntilProviderReportsNoNextPage() {
    var round = new SofaScoreDtos.TournamentRound(1, "Round 1", null, null);
    when(matches.fetchRounds(17L, 52186L, 900L)).thenReturn(List.of(round));
    when(matches.syncByRound(17L, 52186L, 900L, round, 0))
        .thenReturn(
            new SofaScoreMatchIngestionService.RoundMatchSyncResult(
                new SofaScoreMatchIngestionService.MatchSyncResult(
                    1, 1, 0, 0, List.of(1001L), List.of()),
                true));
    when(matches.syncByRound(17L, 52186L, 900L, round, 1))
        .thenReturn(
            new SofaScoreMatchIngestionService.RoundMatchSyncResult(
                new SofaScoreMatchIngestionService.MatchSyncResult(
                    1, 1, 0, 0, List.of(1002L), List.of()),
                false));

    var result = service.sync(17L, 52186L, 900L);

    assertThat(result.discoveredEvents()).isEqualTo(2);
    assertThat(result.uniqueEvents()).isEqualTo(2);
    assertThat(result.complete()).isTrue();
    verify(matches).syncByRound(17L, 52186L, 900L, round, 1);
  }

  @Test
  void reportsIncompleteWhenRoundExceedsMaximumPageCount() {
    var round = new SofaScoreDtos.TournamentRound(1, "Round 1", null, null);
    when(matches.fetchRounds(17L, 52186L, 900L)).thenReturn(List.of(round));
    when(matches.syncByRound(
            org.mockito.ArgumentMatchers.eq(17L),
            org.mockito.ArgumentMatchers.eq(52186L),
            org.mockito.ArgumentMatchers.eq(900L),
            org.mockito.ArgumentMatchers.eq(round),
            org.mockito.ArgumentMatchers.anyInt()))
        .thenAnswer(
            invocation ->
                new SofaScoreMatchIngestionService.RoundMatchSyncResult(
                    new SofaScoreMatchIngestionService.MatchSyncResult(
                        1, 1, 0, 0, List.of(1001L), List.of()),
                    true));

    var result = service.sync(17L, 52186L, 900L);

    assertThat(result.complete()).isFalse();
    assertThat(result.rounds())
        .singleElement()
        .satisfies(roundResult -> assertThat(roundResult.pageLimitReached()).isTrue());
    assertThat(result.warnings()).anyMatch(warning -> warning.contains("exceeded 50 pages"));
    verify(matches, times(50))
        .syncByRound(
            org.mockito.ArgumentMatchers.eq(17L),
            org.mockito.ArgumentMatchers.eq(52186L),
            org.mockito.ArgumentMatchers.eq(900L),
            org.mockito.ArgumentMatchers.eq(round),
            org.mockito.ArgumentMatchers.anyInt());
  }

  @Test
  void rejectsMissingRoundMetadata() {
    when(matches.fetchRounds(17L, 52186L, 900L)).thenReturn(List.of());
    org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.sync(17L, 52186L, 900L))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("no rounds");
  }

  @Test
  void rejectsNonPositiveIdentifiersBeforeCallingProviders() {
    org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.sync(0, 52186L, 900L))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
