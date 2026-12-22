package com.h2football.module.content.domain.repository;

import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContentDraftRepository extends JpaRepository<ContentDraft, Long> {
  Optional<ContentDraft>
      findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
          Long matchId, Provider provider, String modelVersion, String templateVersion);

  @EntityGraph(
      attributePaths = {
        "match",
        "match.season",
        "match.season.league",
        "match.homeTeam",
        "match.awayTeam",
        "analytics",
        "evidence"
      })
  List<ContentDraft> findAllByMatchIdOrderByCreatedAtDesc(Long matchId);

  @EntityGraph(
      attributePaths = {
        "match",
        "match.season",
        "match.season.league",
        "match.homeTeam",
        "match.awayTeam",
        "analytics",
        "evidence"
      })
  Page<ContentDraft> findAllByStatusOrderByCreatedAtAsc(
      ContentDraftStatus status, Pageable pageable);

  @EntityGraph(attributePaths = {"match"})
  List<ContentDraft>
      findAllByMatchIdInAndProviderAndModelVersionInAndTemplateVersionOrderByRevisionDesc(
          java.util.Collection<Long> matchIds,
          Provider provider,
          java.util.Collection<String> modelVersions,
          String templateVersion);

  @Override
  @EntityGraph(
      attributePaths = {
        "match",
        "match.season",
        "match.season.league",
        "match.homeTeam",
        "match.awayTeam",
        "analytics",
        "evidence"
      })
  Optional<ContentDraft> findById(Long id);
}
