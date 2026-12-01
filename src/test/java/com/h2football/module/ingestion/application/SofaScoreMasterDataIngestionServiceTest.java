package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.masterdata.application.MasterDataImportApplicationService;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScoreLeagueSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreSeasonSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreTeamSnapshot;
import java.util.List;
import org.junit.jupiter.api.Test;

class SofaScoreMasterDataIngestionServiceTest {
  private final SofaScoreMasterDataProvider provider = mock(SofaScoreMasterDataProvider.class);
  private final MasterDataImportApplicationService masterData =
      mock(MasterDataImportApplicationService.class);
  private final SofaScoreMasterDataIngestionService service =
      new SofaScoreMasterDataIngestionService(provider, masterData);

  @Test
  void delegatesSeasonImportToMasterDataService() {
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
                    List.of(new SofaScoreSeasonSnapshot("52186", "2025", "2025/2026", true)))));

    var result = service.syncLeagues(List.of(17L));

    assertThat(result.importedSeasons()).isEqualTo(1);
    verify(masterData)
        .importSeason(Provider.SOFASCORE, league, "52186", "2025", "2025/2026");
  }

  @Test
  void importsAllDiscoveredTeamsUsingCanonicalMasterDataService() {
    when(provider.fetchTeams(17L, 52186L))
        .thenReturn(
            List.of(
                new SofaScoreTeamSnapshot("42", "Manchester City"),
                new SofaScoreTeamSnapshot("33", "Liverpool")));
    when(masterData.importTeam(Provider.SOFASCORE, "42", "Manchester City"))
        .thenReturn(mock(Team.class));
    when(masterData.importTeam(Provider.SOFASCORE, "33", "Liverpool"))
        .thenReturn(mock(Team.class));

    var result = service.syncTeams(17L, 52186L);

    assertThat(result.discoveredTeams()).isEqualTo(2);
    assertThat(result.importedTeams()).isEqualTo(2);
    assertThat(result.skippedTeams()).isZero();
    verify(masterData).importTeam(Provider.SOFASCORE, "42", "Manchester City");
    verify(masterData).importTeam(Provider.SOFASCORE, "33", "Liverpool");
  }

  @Test
  void rejectsInvalidTournamentOrSeasonIdentifiersBeforeCallingProvider() {
    org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.syncTeams(0L, 52186L))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
