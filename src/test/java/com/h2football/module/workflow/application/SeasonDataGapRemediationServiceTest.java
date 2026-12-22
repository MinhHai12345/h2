package com.h2football.module.workflow.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.ingestion.application.SofaScoreMatchLineupIngestionService;
import com.h2football.module.ingestion.application.SofaScoreMatchStatisticsIngestionService;
import com.h2football.module.ingestion.application.SofaScorePlayerMatchStatisticsIngestionService;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.match.domain.model.Match;
import com.h2football.module.match.domain.model.MatchStatus;
import com.h2football.module.match.domain.repository.MatchRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SeasonDataGapRemediationServiceTest {
  private MatchRepository matches;
  private ExternalIdentityService identities;
  private SofaScoreMatchStatisticsIngestionService statistics;
  private SofaScoreMatchLineupIngestionService lineups;
  private SofaScorePlayerMatchStatisticsIngestionService playerStatistics;
  private SeasonDataGapRemediationService service;
  private Match match;

  @BeforeEach
  void setUp() {
    matches = mock(MatchRepository.class);
    identities = mock(ExternalIdentityService.class);
    statistics = mock(SofaScoreMatchStatisticsIngestionService.class);
    lineups = mock(SofaScoreMatchLineupIngestionService.class);
    playerStatistics = mock(SofaScorePlayerMatchStatisticsIngestionService.class);
    service =
        new SeasonDataGapRemediationService(
            matches, identities, statistics, lineups, playerStatistics);
    Season season = mock(Season.class);
    when(season.getId()).thenReturn(42L);
    match = mock(Match.class);
    when(match.getSeason()).thenReturn(season);
    when(match.getStatus()).thenReturn(MatchStatus.FINISHED);
    when(matches.findById(501L)).thenReturn(Optional.of(match));
    when(identities.findExternalId(ResourceType.MATCH, Provider.SOFASCORE, 501L))
        .thenReturn(Optional.of("9001"));
  }

  @Test
  void reprocessesOnlyRequestedStreamsAndDeduplicatesMatchIds() {
    var result =
        service.remediate(
            42L,
            List.of(501L, 501L),
            List.of(
                SeasonDataGapRemediationService.DataStream.EXPECTED_GOALS,
                SeasonDataGapRemediationService.DataStream.CONFIRMED_LINEUP));

    assertThat(result.matchesRequested()).isEqualTo(1);
    assertThat(result.streamTasks()).isEqualTo(2);
    assertThat(result.succeeded()).isEqualTo(2);
    assertThat(result.failed()).isZero();
    verify(statistics).sync(9001L);
    verify(lineups).sync(9001L);
    verifyNoInteractions(playerStatistics);
  }

  @Test
  void continuesOtherStreamsWhenOneProviderRequestFails() {
    doThrow(new IllegalStateException("provider temporarily unavailable"))
        .when(statistics)
        .sync(9001L);

    var result =
        service.remediate(
            42L,
            List.of(501L),
            List.of(
                SeasonDataGapRemediationService.DataStream.EXPECTED_GOALS,
                SeasonDataGapRemediationService.DataStream.CONFIRMED_LINEUP));

    assertThat(result.succeeded()).isEqualTo(1);
    assertThat(result.failed()).isEqualTo(1);
    assertThat(result.results().get(0).error()).contains("temporarily unavailable");
    verify(lineups).sync(9001L);
  }

  @Test
  void rejectsMatchesOutsideSeasonAndNonFinishedMatches() {
    when(matches.findById(501L)).thenReturn(Optional.empty());
    assertThatThrownBy(
            () ->
                service.remediate(
                    42L,
                    List.of(501L),
                    List.of(SeasonDataGapRemediationService.DataStream.EXPECTED_GOALS)))
        .isInstanceOf(IllegalArgumentException.class);

    when(matches.findById(501L)).thenReturn(Optional.of(match));
    when(match.getStatus()).thenReturn(MatchStatus.NOT_STARTED);
    assertThatThrownBy(
            () ->
                service.remediate(
                    42L,
                    List.of(501L),
                    List.of(SeasonDataGapRemediationService.DataStream.EXPECTED_GOALS)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void validatesBatchSizeAndDuplicateStreams() {
    assertThatThrownBy(
            () ->
                service.remediate(
                    42L,
                    List.of(),
                    List.of(SeasonDataGapRemediationService.DataStream.EXPECTED_GOALS)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () ->
                service.remediate(
                    42L,
                    List.of(501L),
                    List.of(
                        SeasonDataGapRemediationService.DataStream.EXPECTED_GOALS,
                        SeasonDataGapRemediationService.DataStream.EXPECTED_GOALS)))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
