package com.h2football.module.ingestion.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.player.application.PlayerApplicationService;
import com.h2football.module.player.application.PlayerApplicationService.PlayerInput;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScorePlayerSnapshot;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SofaScorePlayerRosterIngestionService {
  private static final Provider PROVIDER = Provider.SOFASCORE;

  private final SofaScoreMasterDataProvider provider;
  private final ExternalIdentityService identities;
  private final PlayerApplicationService players;

  public SofaScorePlayerRosterIngestionService(
      SofaScoreMasterDataProvider provider,
      ExternalIdentityService identities,
      PlayerApplicationService players) {
    this.provider = provider;
    this.identities = identities;
    this.players = players;
  }

  public PlayerRosterSyncResult sync(long sofaScoreTeamId) {
    if (sofaScoreTeamId <= 0) {
      throw new IllegalArgumentException("sofaScoreTeamId must be positive");
    }
    identities
        .findCanonicalId(ResourceType.TEAM, PROVIDER, Long.toString(sofaScoreTeamId))
        .orElseThrow(
            () ->
                new IllegalStateException(
                    "SofaScore team is not mapped; synchronize teams before player rosters"));

    List<SofaScorePlayerSnapshot> snapshots = provider.fetchTeamPlayers(sofaScoreTeamId);
    int imported = 0;
    for (SofaScorePlayerSnapshot snapshot : snapshots) {
      players.upsertFromProvider(
          PROVIDER,
          snapshot.externalId(),
          new PlayerInput(
              snapshot.name(), snapshot.shortName(), snapshot.slug(), snapshot.position()));
      imported++;
    }
    return new PlayerRosterSyncResult(sofaScoreTeamId, snapshots.size(), imported, 0);
  }

  public record PlayerRosterSyncResult(
      long sofaScoreTeamId, int discoveredPlayers, int importedPlayers, int skippedPlayers) {}
}
