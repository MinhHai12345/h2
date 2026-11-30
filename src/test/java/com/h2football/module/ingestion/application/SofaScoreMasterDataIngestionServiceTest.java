package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.masterdata.application.MasterDataImportApplicationService;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScoreLeagueSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreSeasonSnapshot;
import java.util.List;
import org.junit.jupiter.api.Test;

class SofaScoreMasterDataIngestionServiceTest {
  private final SofaScoreMasterDataProvider provider = mock(SofaScoreMasterDataProvider.class);
  private final MasterDataImportApplicationService masterData = mock(MasterDataImportApplicationService.class);
  private final SofaScoreMasterDataIngestionService service =
      new SofaScoreMasterDataIngestionService(provider, masterData);

  @Test
  void delegatesSeasonImportAndReportsCreatedAndSkipped() {
    League league = mock(League.class);
    when(masterData.importLeague(Provider.SOFASCORE, "17", "SOFASCORE_17", "Premier League"))
        .thenReturn(league);
    when(provider.fetchLeagues(List.of(17L))).thenReturn(List.of(
        new SofaScoreLeagueSnapshot("17", "Premier League", List.of(
            new SofaScoreSeasonSnapshot("52186", "2025", "2025/2026", true),
            new SofaScoreSeasonSnapshot("52185", "2024", "2024/2025", false)))));
    when(masterData.importSeason(Provider.SOFASCORE, league, "52186", "2025", "2025/2026"))
        .thenReturn(true);
    when(masterData.importSeason(Provider.SOFASCORE, league, "52185", "2024", "2024/2025"))
        .thenReturn(false);

    var result = service.syncLeagues(List.of(17L));

    assertThat(result.discoveredSeasons()).isEqualTo(2);
    assertThat(result.importedSeasons()).isEqualTo(1);
    assertThat(result.skippedSeasons()).isEqualTo(1);
    verify(masterData).importSeason(Provider.SOFASCORE, league, "52186", "2025", "2025/2026");
    verify(masterData).importSeason(Provider.SOFASCORE, league, "52185", "2024", "2024/2025");
  }
}
