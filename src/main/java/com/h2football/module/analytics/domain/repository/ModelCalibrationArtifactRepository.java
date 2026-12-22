package com.h2football.module.analytics.domain.repository;

import com.h2football.module.analytics.domain.model.ModelCalibrationArtifact;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModelCalibrationArtifactRepository
    extends JpaRepository<ModelCalibrationArtifact, Long> {
  List<ModelCalibrationArtifact> findAllByProviderAndModelVersionOrderByRegisteredAtDesc(
      Provider provider, String modelVersion);
}
