package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.EditorialExperimentAssignment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EditorialExperimentAssignmentRepository
    extends JpaRepository<EditorialExperimentAssignment, Long> {
  boolean existsByExperimentIdAndDraftId(Long experimentId, Long draftId);

  long countByExperimentIdAndVariantKey(Long experimentId, String variantKey);

  long countByExperimentId(Long experimentId);

  Optional<EditorialExperimentAssignment> findByExperimentIdAndRequestKey(
      Long experimentId, String requestKey);

  List<EditorialExperimentAssignment> findAllByExperimentIdOrderByAssignedAtAsc(Long experimentId);
}
