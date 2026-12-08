package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.EditorialExperiment;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EditorialExperimentRepository extends JpaRepository<EditorialExperiment, Long> {
  Optional<EditorialExperiment> findById(Long id);
}
