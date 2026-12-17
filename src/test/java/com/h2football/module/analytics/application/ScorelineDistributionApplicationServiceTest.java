package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ScorelineDistributionApplicationServiceTest {
  private MatchAnalyticsApplicationService snapshots;
  private ScorelineDistributionApplicationService service;
  private MatchAnalytics snapshot;

  @BeforeEach
  void setUp() {
    snapshots = mock(MatchAnalyticsApplicationService.class);
    snapshot = mock(MatchAnalytics.class);
    service =
        new ScorelineDistributionApplicationService(
            snapshots, new ScorelineDistributionCalculator());
  }

  @Test
  void derivesDistributionFromReadyPersistedAnalytics() {
    when(snapshots.findByMatch(42L, Provider.SOFASCORE)).thenReturn(snapshot);
    when(snapshot.getStatus()).thenReturn(MatchAnalyticsStatus.READY);
    when(snapshot.getHomeExpectedGoals()).thenReturn(new BigDecimal("1.40"));
    when(snapshot.getAwayExpectedGoals()).thenReturn(new BigDecimal("0.90"));

    var result = service.calculate(42L, Provider.SOFASCORE);

    assertThat(result.scorelines()).hasSize(121);
    assertThat(result.homeExpectedGoals()).isEqualByComparingTo("1.400000");
    assertThat(result.awayExpectedGoals()).isEqualByComparingTo("0.900000");
  }

  @Test
  void refusesSnapshotsWithoutSufficientAnalyticsData() {
    when(snapshots.findByMatch(42L, Provider.SOFASCORE)).thenReturn(snapshot);
    when(snapshot.getStatus()).thenReturn(MatchAnalyticsStatus.INSUFFICIENT_DATA);

    assertThatThrownBy(() -> service.calculate(42L, Provider.SOFASCORE))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ready match analytics");
  }
}
