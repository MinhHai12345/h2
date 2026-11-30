package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.application.MasterDataImportApplicationService;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScoreLeagueSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreSeasonSnapshot;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SofaScoreMasterDataIngestionServiceTest {
  private final SofaScoreMasterDataProvider provider = mock(SofaScoreMasterDataProvider.class);
  private final MasterDataImportApplicationService masterData = mock(MasterDataImportApplicationService.class);
  private final SeasonRepository seasons = mock(SeasonRepository.class);
  private final ExternalIdentityService identities = mock(ExternalIdentityService.class);
  private final SofaScoreMasterDataIngestionService service =
      new SofaScoreMasterDataIngestionService(provider, masterData, seasons, identities);

  @Test
  void importsSeasonAndRegistersExternalIdentity() {
    League league = mock(League.class);
    Season persisted = mock(Season.class);
    when(league.getId()).thenReturn(10L);
    when(persisted.getId()).thenReturn(20L);
    when(masterData.importLeague(Provider.SOFASCORE, "17", "SOFASCORE_17", "Premier League"))
        .thenReturn(league);
    when(provider.fetchLeagues(List.of(17L))).thenReturn(List.of(
        new SofaScoreLeagueSnapshot("17", "Premier League",
            List.of(new SofaScoreSeasonSnapshot("52186", "2025", "2025/2026", true)))));
    when(identities.findCanonicalId(ResourceType.SEASON, Provider.SOFASCORE, "52186"))
        .thenReturn(Optional.empty());
    when(seasons.findAllByLeagueIdOrderByStartDateDesc(10L)).thenReturn(List.of());
    when(seasons.save(any(Season.class))).thenReturn(persisted);

    var result = service.syncLeagues(List.of(17L));

    assertThat(result.discoveredSeasons()).isEqualTo(1);
    assertThat(result.importedSeasons()).isEqualTo(1);
    assertThat(result.skippedSeasons()).isEqualTo(0);
    verify(seasons).save(argThat(season ->
        season.getSeasonCode().equals("2025/2026")
            && season.getStartDate().toString().equals("2025-07-01")
            && season.getEndDate().toString().equals("2026-06-30")));
    verify(identities).register(ResourceType.SEASON, Provider.SOFASCORE, "52186", 20L);
  }

  @Test
  void linksSeasonToExistingCanonicalSeasonByCode() {
    League league = mock(League.class);
    Season existing = mock(Season.class);
    when(league.getId()).thenReturn(10L);
    when(existing.getSeasonCode()).thenReturn("2025/2026");
    when(existing.getId()).thenReturn(30L);
    when(masterData.importLeague(Provider.SOFASCORE, "17", "SOFASCORE_17", "Premier League"))
        .thenReturn(league);
    when(provider.fetchLeagues(List.of(17L))).thenReturn(List.of(
        new SofaScoreLeagueSnapshot("17", "Premier League",
            List.of(new SofaScoreSeasonSnapshot("52186", "2025", "2025/2026", true)))));
    when(identities.findCanonicalId(ResourceType.SEASON, Provider.SOFASCORE, "52186"))
        .thenReturn(Optional.empty());
    when(seasons.findAllByLeagueIdOrderByStartDateDesc(10L)).thenReturn(List.of(existing));

    var result = service.syncLeagues(List.of(17L));

    assertThat(result.importedSeasons()).isZero();
    assertThat(result.skippedSeasons()).isEqualTo(1);
    verify(identities).register(ResourceType.SEASON, Provider.SOFASCORE, "52186", 30L);
    verify(seasons, never()).save(any());
  }
}
