package com.h2football.module.competition.application;

import com.h2football.module.competition.domain.model.*;
import com.h2football.module.competition.domain.repository.*;
import com.h2football.module.masterdata.application.MasterDataNotFoundException;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CompetitionStructureApplicationService {
  private final SeasonRepository seasons;
  private final CompetitionStageRepository stages;
  private final CompetitionRoundRepository rounds;
  private final CompetitionGroupRepository groups;

  public CompetitionStructureApplicationService(SeasonRepository seasons,
      CompetitionStageRepository stages, CompetitionRoundRepository rounds,
      CompetitionGroupRepository groups) {
    this.seasons = seasons; this.stages = stages; this.rounds = rounds; this.groups = groups;
  }

  public CompetitionStage createStage(Long seasonId, String code, String name,
      CompetitionStageType type, int displayOrder, LocalDate startDate, LocalDate endDate) {
    Season season = seasons.findById(seasonId)
        .orElseThrow(() -> new MasterDataNotFoundException("Season", seasonId));
    return stages.save(new CompetitionStage(season, code, name, type, displayOrder, startDate, endDate));
  }

  public CompetitionRound createRound(Long stageId, String code, String name, int roundNumber,
      LocalDate startDate, LocalDate endDate) {
    CompetitionStage stage = stages.findById(stageId)
        .orElseThrow(() -> new IllegalArgumentException("Unknown competition stage " + stageId));
    return rounds.save(new CompetitionRound(stage, code, name, roundNumber, startDate, endDate));
  }

  public CompetitionGroup createGroup(Long stageId, String code, String name, int displayOrder) {
    CompetitionStage stage = stages.findById(stageId)
        .orElseThrow(() -> new IllegalArgumentException("Unknown competition stage " + stageId));
    return groups.save(new CompetitionGroup(stage, code, name, displayOrder));
  }

  @Transactional(readOnly = true)
  public List<CompetitionStage> findStages(Long seasonId) {
    return stages.findAllBySeasonIdOrderByDisplayOrderAsc(seasonId);
  }
  @Transactional(readOnly = true)
  public List<CompetitionRound> findRounds(Long stageId) {
    return rounds.findAllByStageIdOrderByRoundNumberAsc(stageId);
  }
  @Transactional(readOnly = true)
  public List<CompetitionGroup> findGroups(Long stageId) {
    return groups.findAllByStageIdOrderByDisplayOrderAsc(stageId);
  }
}
