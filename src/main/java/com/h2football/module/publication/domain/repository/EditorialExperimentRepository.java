package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.EditorialExperiment;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EditorialExperimentRepository extends JpaRepository<EditorialExperiment, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select experiment from EditorialExperiment experiment where experiment.id = :id")
  Optional<EditorialExperiment> findByIdForUpdate(@Param("id") Long id);
}
