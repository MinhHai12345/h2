package com.h2football.module.analytics.domain.repository;
import com.h2football.module.analytics.domain.model.ModelArtifact;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ModelArtifactRepository extends JpaRepository<ModelArtifact,Long> {
  Optional<ModelArtifact> findByProviderAndModelVersion(Provider provider,String modelVersion);
  List<ModelArtifact> findAllByProviderOrderByRegisteredAtDesc(Provider provider);
  long countByProvider(Provider provider);
}
