package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.EditorialExperimentVariant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EditorialExperimentVariantRepository
    extends JpaRepository<EditorialExperimentVariant, Long> {
  List<EditorialExperimentVariant> findAllByExperimentIdOrderByVariantKeyAsc(Long experimentId);

  Optional<EditorialExperimentVariant> findByExperimentIdAndVariantKey(
      Long experimentId, String variantKey);

  boolean existsByExperimentIdAndVariantKey(Long experimentId, String variantKey);
}
