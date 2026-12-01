package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.application.MasterDataImportApplicationService;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScoreLeagueSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreSeasonSnapshot;
import java.util.List;
import org.junit.jupiter.api.Test;

class SofaScoreMasterDataIngestionServiceTest {
  private final SofaScoreMasterDataProvider provider = mock(SofaScoreMasterDataProvider.class);
  private final MasterDataImportApplicationService masterData =
      mock(MasterDataImportApplicationService.class);
  private final ExternalIdentityService identities = mock(ExternalIdentityService.class);
  private final SofaScoreMasterDataIngestionService service =
      new SofaScoreMasterDataIngestionService(provider, masterData, identities);

  @Test
  void importsSeasonsAndPersistsSofaScoreLeagueSlugs() {
    League league = mock(League.class);
    Season season = mock(Season.class);
    when(masterData.importLeague(Provider.SOFASCORE, "17", "SOFASCORE_17", "Premier League"))
        .thenReturn(league);
    when(masterData.importSeason(Provider.SOFASCORE, league, "52186", "2025", "2025/2026"))
        .thenReturn(season);
    when(provider.fetchLeagues(List.of(17L)))
        .thenReturn(
            List.of(
                new SofaScoreLeagueSnapshot(
                    "17",
                    "Premier League",
                    "premier-league",
                    "england",
                    List.of(
                        new SofaScoreSeasonSnapshot("52186", "2025", "2025/2026", true)))));

    var result = service.syncLeagues(List.of(17L));

    assertThat(result.importedSeasons()).isEqualTo(1);
    verify(masterData)
        .importSeason(Provider.SOFASCORE, league, "52186", "2025", "2025/2026");
    verify(identities)
        .updateProviderSlugs(
            ResourceType.LEAGUE, Provider.SOFASCORE, "17", "premier-league", "england");
  }
}
