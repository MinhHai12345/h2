package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.ContentGenerationAlert;
import com.h2football.module.publication.domain.model.ContentGenerationAlertStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContentGenerationAlertRepository
    extends JpaRepository<ContentGenerationAlert, Long> {
  Optional<ContentGenerationAlert> findByAlertCode(String alertCode);

  List<ContentGenerationAlert> findAllByStatusOrderByLastDetectedAtDesc(
      ContentGenerationAlertStatus status);

  List<ContentGenerationAlert> findAllByOrderByLastDetectedAtDesc();
}
