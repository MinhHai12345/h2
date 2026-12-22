package com.h2football.module.analytics.domain.repository;

import com.h2football.module.analytics.domain.model.ModelCalibrationArtifact;
import com.h2football.module.analytics.domain.model.CalibrationArtifactStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModelCalibrationArtifactRepository
    extends JpaRepository<ModelCalibrationArtifact, Long> {
  List<ModelCalibrationArtifact> findAllByProviderAndModelVersionOrderByRegisteredAtDesc(
      Provider provider, String modelVersion);
  Optional<ModelCalibrationArtifact> findFirstByProviderAndModelVersionAndStatus(
      Provider provider, String modelVersion, CalibrationArtifactStatus status);
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select artifact from ModelCalibrationArtifact artifact where artifact.id = :id")
  Optional<ModelCalibrationArtifact> findByIdForUpdate(@Param("id") Long id);
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select artifact from ModelCalibrationArtifact artifact where artifact.provider = :provider and artifact.modelVersion = :modelVersion order by artifact.id")
  List<ModelCalibrationArtifact> findAllByProviderAndModelVersionForUpdate(
      @Param("provider") Provider provider, @Param("modelVersion") String modelVersion);
}
