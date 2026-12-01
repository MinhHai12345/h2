package com.h2football.module.ingestion.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.provider.sofascore.SofaScoreUrlBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SofaScorePageUrlService {
  private final ExternalIdentityService identities;
  private final SofaScoreUrlBuilder urlBuilder;

  public SofaScorePageUrlService(
      ExternalIdentityService identities, SofaScoreUrlBuilder urlBuilder) {
    this.identities = identities;
    this.urlBuilder = urlBuilder;
  }

  public PageUrl buildTournamentSeasonPageUrl(Long canonicalLeagueId, Long canonicalSeasonId) {
    ExternalIdentity leagueIdentity =
        identities
            .findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, canonicalLeagueId)
            .orElseThrow(
                () ->
                    new IllegalArgumentException(
                        "SofaScore league mapping not found for canonical league "
                            + canonicalLeagueId));
    String seasonExternalId =
        identities
            .findExternalId(ResourceType.SEASON, Provider.SOFASCORE, canonicalSeasonId)
            .orElseThrow(
                () ->
                    new IllegalArgumentException(
                        "SofaScore season mapping not found for canonical season "
                            + canonicalSeasonId));

    String url =
        urlBuilder.buildTournamentSeasonUrl(
            leagueIdentity.getCategorySlug(),
            leagueIdentity.getSlug(),
            leagueIdentity.getExternalId(),
            seasonExternalId);
    return new PageUrl(canonicalLeagueId, canonicalSeasonId, url);
  }

  public record PageUrl(Long leagueId, Long seasonId, String url) {}
}
