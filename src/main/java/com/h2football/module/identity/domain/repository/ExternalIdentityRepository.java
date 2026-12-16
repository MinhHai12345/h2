package com.h2football.module.identity.domain.repository;

import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExternalIdentityRepository extends JpaRepository<ExternalIdentity, Long> {
  List<ExternalIdentity> findAllByResourceTypeAndProviderAndActiveTrue(
      ResourceType resourceType, Provider provider);

  Optional<ExternalIdentity> findByResourceTypeAndProviderAndExternalId(
      ResourceType resourceType, Provider provider, String externalId);

  List<ExternalIdentity> findAllByResourceTypeAndProviderAndCanonicalId(
      ResourceType resourceType, Provider provider, Long canonicalId);

  /**
   * Atomically creates a provider identity without changing an existing mapping.
   *
   * <p>The unique source key is the concurrency boundary: concurrent ingestion workers may both
   * attempt the insert, but only one row can be created. The duplicate-key branch deliberately
   * performs a no-op so the caller can validate the canonical ID after the statement.
   */
  @Modifying
  @Query(
      value =
          """
          INSERT INTO external_identities (
              resource_type, provider, external_id, canonical_id, mapping_status, is_active,
              first_seen_at, last_seen_at, created_at, updated_at
          ) VALUES (
              :resourceType, :provider, :externalId, :canonicalId, 'VERIFIED', TRUE,
              CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)
          )
          ON DUPLICATE KEY UPDATE id = id
          """,
      nativeQuery = true)
  int insertIfAbsent(
      @Param("resourceType") String resourceType,
      @Param("provider") String provider,
      @Param("externalId") String externalId,
      @Param("canonicalId") Long canonicalId);
}
