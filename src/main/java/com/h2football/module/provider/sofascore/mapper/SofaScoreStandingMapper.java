package com.h2football.module.provider.sofascore.mapper;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import com.h2football.module.provider.sofascore.model.SofaScoreStandingSnapshot;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class SofaScoreStandingMapper {
  private final SofaScoreMasterDataMapper masterDataMapper;

  public SofaScoreStandingMapper(SofaScoreMasterDataMapper masterDataMapper) {
    this.masterDataMapper = masterDataMapper;
  }

  public List<SofaScoreStandingSnapshot> toSnapshots(
      List<SofaScoreDtos.StandingGroup> groups) {
    if (groups == null || groups.isEmpty()) {
      return List.of();
    }
    List<SofaScoreStandingSnapshot> snapshots = new ArrayList<>();
    for (SofaScoreDtos.StandingGroup group : groups) {
      if (group == null || group.rows() == null) {
        continue;
      }
      String tableType = requiredOrDefault(group.type(), "total");
      String groupName = requiredOrDefault(group.name(), tableType);
      for (SofaScoreDtos.StandingRow row : group.rows()) {
        if (row == null || row.position() == null || row.position() <= 0) {
          continue;
        }
        var team = masterDataMapper.toTeamSnapshot(row.team());
        if (team == null) {
          continue;
        }
        String promotion =
            row.promotion() == null || row.promotion().text() == null
                ? null
                : row.promotion().text().trim();
        snapshots.add(
            new SofaScoreStandingSnapshot(
                team.externalId(),
                team.name(),
                tableType,
                groupName,
                row.position(),
                row.matches(),
                row.wins(),
                row.draws(),
                row.losses(),
                row.scoresFor(),
                row.scoresAgainst(),
                row.points(),
                promotion == null || promotion.isBlank() ? null : promotion));
      }
    }
    return List.copyOf(snapshots);
  }

  private String requiredOrDefault(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }
}
