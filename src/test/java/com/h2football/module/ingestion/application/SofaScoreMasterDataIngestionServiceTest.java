package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.masterdata.application.MasterDataImportApplicationService;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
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
                    "17", "Premier League",
                    List.of(new SofaScoreSeasonSnapshot("52186", "2025", "2025/2026", true)))));

    var result = service.syncLeagues(List.of(17L));

    assertThat(result.importedSeasons()).isEqualTo(1);
    verify(masterData)
        .importSeason(Provider.SOFASCORE, league, "52186", "2025", "2025/2026");
  }

  @Test
  void synchronizesTeamsForCurrentSeasonAcrossAllLeagues() {
    League premierLeague = mock(League.class);
    League laLiga = mock(League.class);
    when(provider.fetchLeagues(List.of()))
        .thenReturn(
            List.of(
                new SofaScoreLeagueSnapshot(
                    "17", "Premier League",
                    List.of(new SofaScoreSeasonSnapshot("52186", "2025", "2025/2026", true))),
                new SofaScoreLeagueSnapshot(
                    "8", "LaLiga",
                    List.of(new SofaScoreSeasonSnapshot("61643", "2025", "2025/2026", true)))));
    when(masterData.importLeague(Provider.SOFASCORE, "17", "SOFASCORE_17", "Premier League"))
        .thenReturn(premierLeague);
    when(masterData.importLeague(Provider.SOFASCORE, "8", "SOFASCORE_8", "LaLiga"))
        .thenReturn(laLiga);
    when(provider.fetchTeams(17L, 52186L))
        .thenReturn(List.of(
            new SofaScoreTeamSnapshot("1", "Arsenal"),
            new SofaScoreTeamSnapshot("2", "Liverpool")));
    when(provider.fetchTeams(8L, 61643L))
        .thenReturn(List.of(new SofaScoreTeamSnapshot("3", "Barcelona")));

    var result = service.syncCurrentSeasonTeams();

    assertThat(result.discoveredLeagues()).isEqualTo(2);
    assertThat(result.synchronizedLeagues()).isEqualTo(2);
    assertThat(result.skippedLeagues()).isZero();
    assertThat(result.importedTeams()).isEqualTo(3);
    verify(masterData).importSeason(Provider.SOFASCORE, premierLeague, "52186", "2025", "2025/2026");
    verify(masterData).importSeason(Provider.SOFASCORE, laLiga, "61643", "2025", "2025/2026");
    verify(masterData).importTeam(Provider.SOFASCORE, "1", "Arsenal");
    verify(masterData).importTeam(Provider.SOFASCORE, "2", "Liverpool");
    verify(masterData).importTeam(Provider.SOFASCORE, "3", "Barcelona");
  }

  @Test
  void skipsLeagueWhenCurrentSeasonIsMissingOrAmbiguous() {
    when(provider.fetchLeagues(List.of()))
        .thenReturn(
            List.of(
                new SofaScoreLeagueSnapshot("17", "Premier League", List.of()),
                new SofaScoreLeagueSnapshot(
                    "8", "LaLiga",
                    List.of(
                        new SofaScoreSeasonSnapshot("1", "2024", "2024/2025", true),
                        new SofaScoreSeasonSnapshot("2", "2025", "2025/2026", true)))));

    var result = service.syncCurrentSeasonTeams();

    assertThat(result.discoveredLeagues()).isEqualTo(2);
    assertThat(result.synchronizedLeagues()).isZero();
    assertThat(result.skippedLeagues()).isEqualTo(2);
    assertThat(result.warnings()).hasSize(2);
    verifyNoInteractions(masterData);
    verify(provider, never()).fetchTeams(anyLong(), anyLong());
  }
}
