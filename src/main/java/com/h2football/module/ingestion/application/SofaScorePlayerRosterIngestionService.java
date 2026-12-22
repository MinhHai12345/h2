package com.h2football.module.ingestion.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.domain.model.TeamSeason;
import com.h2football.module.player.application.PlayerApplicationService;
import com.h2football.module.player.application.PlayerApplicationService.PlayerInput;
import com.h2football.module.player.application.PlayerTeamMembershipApplicationService;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScorePlayerSnapshot;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SofaScorePlayerRosterIngestionService {
  private static final Provider PROVIDER = Provider.SOFASCORE;

  private final SofaScoreMasterDataProvider provider;
  private final ExternalIdentityService identities;
  private final PlayerApplicationService players;
  private final PlayerTeamMembershipApplicationService memberships;

  public SofaScorePlayerRosterIngestionService(
      SofaScoreMasterDataProvider provider,
      ExternalIdentityService identities,
      PlayerApplicationService players,
      PlayerTeamMembershipApplicationService memberships) {
    this.provider = provider;
    this.identities = identities;
    this.players = players;
    this.memberships = memberships;
  }

  public PlayerRosterSyncResult sync(long sofaScoreTeamId) {
    return sync(sofaScoreTeamId, null);
  }

  public PlayerRosterSyncResult sync(long sofaScoreTeamId, TeamSeason teamSeason) {
    if (sofaScoreTeamId <= 0) {
      throw new IllegalArgumentException("sofaScoreTeamId must be positive");
    }
    Long canonicalTeamId =
        identities
            .findCanonicalId(ResourceType.TEAM, PROVIDER, Long.toString(sofaScoreTeamId))
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        "SofaScore team is not mapped; synchronize teams before player rosters"));

    if (teamSeason != null
        && (teamSeason.getTeam() == null
            || !canonicalTeamId.equals(teamSeason.getTeam().getId()))) {
      throw new IllegalArgumentException(
          "SofaScore team mapping does not match the supplied team-season relationship");
    }

    List<SofaScorePlayerSnapshot> snapshots = provider.fetchTeamPlayers(sofaScoreTeamId);
    if (snapshots == null) {
      return new PlayerRosterSyncResult(sofaScoreTeamId, 0, 0, 0, 0);
    }

    int imported = 0;
    int skipped = 0;
    int membershipRecords = 0;
    int closedMemberships = 0;
    Set<Long> activePlayerIds = new LinkedHashSet<>();
    for (SofaScorePlayerSnapshot snapshot : snapshots) {
      if (snapshot == null
          || snapshot.externalId() == null
          || snapshot.externalId().isBlank()
          || snapshot.name() == null
          || snapshot.name().isBlank()) {
        skipped++;
        continue;
      }

      Long playerId =
          players.upsertFromProvider(
              PROVIDER,
              snapshot.externalId(),
              new PlayerInput(
                  snapshot.name(),
                  snapshot.shortName(),
                  snapshot.slug(),
                  snapshot.position(),
                  snapshot.photoUrl(),
                  snapshot.firstName(),
                  snapshot.lastName(),
                  snapshot.dateOfBirth(),
                  snapshot.heightCm(),
                  snapshot.weightKg(),
                  snapshot.preferredFoot(),
                  snapshot.nationality(),
                  snapshot.secondaryPosition()));
      imported++;
      activePlayerIds.add(playerId);

      if (teamSeason != null) {
        memberships.upsertRosterMembership(
            playerId,
            canonicalTeamId,
            teamSeason.getSeason().getId(),
            snapshot.shirtNumber(),
            snapshot.position());
        membershipRecords++;
      }
    }
    if (teamSeason != null && !snapshots.isEmpty() && skipped == 0) {
      closedMemberships =
          memberships.reconcileRoster(
              canonicalTeamId,
              teamSeason.getSeason().getId(),
              Set.copyOf(activePlayerIds),
              LocalDate.now());
    }
    return new PlayerRosterSyncResult(
        sofaScoreTeamId, snapshots.size(), imported, skipped, membershipRecords, closedMemberships);
  }

  public record PlayerRosterSyncResult(
      long sofaScoreTeamId,
      int discoveredPlayers,
      int importedPlayers,
      int skippedPlayers,
      int upsertedMemberships,
      int closedMemberships) {
    public PlayerRosterSyncResult(
        long sofaScoreTeamId, int discoveredPlayers, int importedPlayers, int skippedPlayers) {
      this(sofaScoreTeamId, discoveredPlayers, importedPlayers, skippedPlayers, 0, 0);
    }

    public PlayerRosterSyncResult(
        long sofaScoreTeamId,
        int discoveredPlayers,
        int importedPlayers,
        int skippedPlayers,
        int upsertedMemberships) {
      this(
          sofaScoreTeamId,
          discoveredPlayers,
          importedPlayers,
          skippedPlayers,
          upsertedMemberships,
          0);
    }
  }
}
