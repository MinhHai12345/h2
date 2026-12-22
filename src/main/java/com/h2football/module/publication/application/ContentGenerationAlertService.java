package com.h2football.module.publication.application;

import com.h2football.module.publication.domain.model.ContentGenerationAlert;
import com.h2football.module.publication.domain.model.ContentGenerationAlertStatus;
import com.h2football.module.publication.domain.repository.ContentGenerationAlertRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ContentGenerationAlertService {
  private final ContentGenerationAlertRepository alerts;
  private final ContentGenerationMonitoringService monitoring;
  private final Clock clock;

  public ContentGenerationAlertService(ContentGenerationAlertRepository alerts,
      ContentGenerationMonitoringService monitoring, Clock clock) {
    this.alerts = alerts;
    this.monitoring = monitoring;
    this.clock = clock;
  }

  public EvaluationResult evaluate(Instant from, Instant to) {
    ContentGenerationMonitoringService.MonitoringReport report = monitoring.report(from, to);
    Instant detectedAt = Instant.now(clock);
    int detected = 0;
    for (ContentGenerationMonitoringService.OperationalInsight insight : report.insights()) {
      if ("GENERATION_HEALTHY".equals(insight.code())
          || "NO_GENERATION_DATA".equals(insight.code())) {
        continue;
      }
      ContentGenerationAlert alert = alerts.findByAlertCode(insight.code())
          .orElseGet(() -> new ContentGenerationAlert(insight.code(), insight.severity(),
              insight.message(), insight.recommendation(), detectedAt));
      if (alert.getId() != null) {
        alert.recordDetection(insight.severity(), insight.message(),
            insight.recommendation(), detectedAt);
      }
      alerts.save(alert);
      detected++;
    }
    return new EvaluationResult(detected, alerts.findAllByOrderByLastDetectedAtDesc());
  }

  @Transactional(readOnly = true)
  public List<ContentGenerationAlert> list(ContentGenerationAlertStatus status) {
    return status == null ? alerts.findAllByOrderByLastDetectedAtDesc()
        : alerts.findAllByStatusOrderByLastDetectedAtDesc(status);
  }

  public ContentGenerationAlert acknowledge(Long id, String operator) {
    ContentGenerationAlert alert = getRequired(id);
    alert.acknowledge(operator, Instant.now(clock));
    return alert;
  }

  public ContentGenerationAlert resolve(Long id, String operator) {
    ContentGenerationAlert alert = getRequired(id);
    alert.resolve(operator, Instant.now(clock));
    return alert;
  }

  private ContentGenerationAlert getRequired(Long id) {
    if (id == null || id <= 0) {
      throw new IllegalArgumentException("A valid alert id is required");
    }
    return alerts.findById(id)
        .orElseThrow(() -> new IllegalArgumentException("Content generation alert not found"));
  }

  public record EvaluationResult(int detectedCount, List<ContentGenerationAlert> alerts) {
    public EvaluationResult {
      alerts = List.copyOf(alerts);
    }
  }
}
