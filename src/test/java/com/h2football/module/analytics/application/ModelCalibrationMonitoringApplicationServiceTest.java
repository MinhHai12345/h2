package com.h2football.module.analytics.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.h2football.module.analytics.domain.model.MatchPredictionSnapshot;
import com.h2football.module.analytics.domain.repository.MatchPredictionSnapshotRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import org.junit.jupiter.api.Test;

class ModelCalibrationMonitoringApplicationServiceTest {
  @Test void reportsInsufficientDataWithoutPublishingUnreliableMetrics() {
    MatchPredictionSnapshotRepository repository = mock(MatchPredictionSnapshotRepository.class);
    MatchPredictionSnapshot first = mock(MatchPredictionSnapshot.class);
    when(first.isEvaluated()).thenReturn(true);
    when(first.getCalibrationVersion()).thenReturn("cal-v1");
    when(repository.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(
        9L, Provider.SOFASCORE)).thenReturn(List.of(first));
    var service = new ModelCalibrationMonitoringApplicationService(repository);

    var report = service.monitor(9L, Provider.SOFASCORE, 10).get(0);

    assertEquals("INSUFFICIENT_DATA", report.status());
    assertNull(report.brierScore());
    assertNull(report.logLoss());
    assertNull(report.expectedCalibrationError());
  }

  @Test void rejectsInvalidMinimumSampleSize() {
    var service = new ModelCalibrationMonitoringApplicationService(
        mock(MatchPredictionSnapshotRepository.class));
    assertThrows(IllegalArgumentException.class,
        () -> service.monitor(9L, Provider.SOFASCORE, 1));
  }
}
