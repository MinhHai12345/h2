package com.h2football.module.analytics.domain.repository;

import com.h2football.module.analytics.domain.model.ModelPromotionApproval;
import com.h2football.module.analytics.domain.model.ModelPromotionApprovalStatus;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ModelPromotionApprovalRepository extends JpaRepository<ModelPromotionApproval, Long> {
  List<ModelPromotionApproval> findAllByOrderByRequestedAtDescIdDesc();
  long countByProviderAndStatus(Provider provider, ModelPromotionApprovalStatus status);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select approval from ModelPromotionApproval approval where approval.id = :id")
  Optional<ModelPromotionApproval> findByIdForUpdate(@Param("id") Long id);
}
