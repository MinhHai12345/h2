package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.EditorialStrategyProfile;
import com.h2football.module.publication.domain.model.EditorialStrategyProfileStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EditorialStrategyProfileRepository
    extends JpaRepository<EditorialStrategyProfile, Long> {
  Optional<EditorialStrategyProfile> findFirstByStatusOrderByIdDesc(
      EditorialStrategyProfileStatus status);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select profile from EditorialStrategyProfile profile where profile.id = :id")
  Optional<EditorialStrategyProfile> findByIdForUpdate(@Param("id") Long id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  List<EditorialStrategyProfile> findAllByStatus(
      EditorialStrategyProfileStatus status);
}
