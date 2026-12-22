package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.ContentGenerationAlert;
import com.h2football.module.publication.domain.model.ContentGenerationAlertStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContentGenerationAlertRepository
    extends JpaRepository<ContentGenerationAlert, Long> {
  Optional<ContentGenerationAlert> findByAlertCode(String alertCode);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      value =
          """
      INSERT INTO content_generation_alerts (
          alert_code, severity, message, recommendation, status,
          first_detected_at, last_detected_at, occurrence_count, version,
          created_at, updated_at
      ) VALUES (
          :alertCode, :severity, :message, :recommendation, 'OPEN',
          :detectedAt, :detectedAt, 1, 0, :detectedAt, :detectedAt
      )
      ON DUPLICATE KEY UPDATE
          first_detected_at = IF(status = 'RESOLVED', VALUES(last_detected_at), first_detected_at),
          occurrence_count = IF(status = 'RESOLVED', 1, occurrence_count + 1),
          acknowledged_by = IF(status = 'RESOLVED', NULL, acknowledged_by),
          acknowledged_at = IF(status = 'RESOLVED', NULL, acknowledged_at),
          resolved_by = IF(status = 'RESOLVED', NULL, resolved_by),
          resolved_at = IF(status = 'RESOLVED', NULL, resolved_at),
          severity = VALUES(severity),
          message = VALUES(message),
          recommendation = VALUES(recommendation),
          last_detected_at = VALUES(last_detected_at),
          status = IF(status = 'RESOLVED', 'OPEN', status),
          version = version + 1,
          updated_at = VALUES(updated_at)
      """,
      nativeQuery = true)
  int recordDetection(
      @Param("alertCode") String alertCode,
      @Param("severity") String severity,
      @Param("message") String message,
      @Param("recommendation") String recommendation,
      @Param("detectedAt") Instant detectedAt);

  List<ContentGenerationAlert> findAllByStatusOrderByLastDetectedAtDesc(
      ContentGenerationAlertStatus status, Pageable pageable);

  List<ContentGenerationAlert> findAllByOrderByLastDetectedAtDesc(Pageable pageable);
}
