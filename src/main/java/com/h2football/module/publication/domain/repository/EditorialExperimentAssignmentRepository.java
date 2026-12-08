package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.EditorialExperimentAssignment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EditorialExperimentAssignmentRepository
    extends JpaRepository<EditorialExperimentAssignment, Long> {
  boolean existsByExperimentIdAndDraftId(Long experimentId, Long draftId);

  long countByExperimentIdAndVariantKey(Long experimentId, String variantKey);

  List<EditorialExperimentAssignment> findAllByExperimentIdOrderByAssignedAtAsc(Long experimentId);
}
