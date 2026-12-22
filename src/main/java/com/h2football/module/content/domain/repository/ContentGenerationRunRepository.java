package com.h2football.module.content.domain.repository;

import com.h2football.module.content.domain.model.ContentGenerationRun;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContentGenerationRunRepository extends JpaRepository<ContentGenerationRun, Long> {
  @Query("""
      select coalesce(sum(coalesce(r.promptTokens, 0) + coalesce(r.completionTokens, 0)), 0)
      from ContentGenerationRun r
      where r.createdAt >= :since and r.status = 'SUCCEEDED'
      """)
  Long sumSuccessfulTokensSince(@Param("since") Instant since);
}
