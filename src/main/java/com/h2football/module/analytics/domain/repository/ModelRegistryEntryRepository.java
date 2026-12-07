package com.h2football.module.analytics.domain.repository;

import com.h2football.module.analytics.domain.model.ModelRegistryEntry;
import com.h2football.module.analytics.domain.model.ModelRegistryStatus;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ModelRegistryEntryRepository extends JpaRepository<ModelRegistryEntry, Long> {
  List<ModelRegistryEntry> findAllByProviderOrderByStatusAscModelVersionAsc(Provider provider);

  Optional<ModelRegistryEntry> findByProviderAndModelVersion(Provider provider, String modelVersion);

  Optional<ModelRegistryEntry> findFirstByProviderAndStatus(Provider provider, ModelRegistryStatus status);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select entry from ModelRegistryEntry entry where entry.provider = :provider and entry.status = :status")
  Optional<ModelRegistryEntry> findByProviderAndStatusForUpdate(
      @Param("provider") Provider provider, @Param("status") ModelRegistryStatus status);
}
