package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SofaScoreSeasonMatchIngestionServiceTest {
  private SofaScoreMatchIngestionService matches;
  private SofaScoreMatchDetailIngestionService matchDetails;
  private SofaScoreSeasonMatchIngestionService service;

  @BeforeEach
  void setUp() {
    matches = mock(SofaScoreMatchIngestionService.class);
    matchDetails = mock(SofaScoreMatchDetailIngestionService.class);
    when(matches.withProviderSession(any()))
        .thenAnswer(invocation -> ((Supplier<?>) invocation.getArgument(0)).get());
    when(matchDetails.sync(anySet()))
        .thenReturn(SofaScoreMatchDetailIngestionService.DetailSyncResult.empty());
    service = new SofaScoreSeasonMatchIngestionService(matches, matchDetails);
  }

  @Test
  void syncTraversesEveryDiscoveredRoundAndDeduplicatesEventsBeforeDetails() {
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
    verify(matchDetails).sync(Set.of(1001L, 1002L, 1003L));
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
    verify(matches).syncByRound(17L, 52186L, 900L, round, 1);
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
