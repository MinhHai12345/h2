package com.h2football.module.competition.api;

import com.h2football.module.competition.application.CompetitionStructureApplicationService;
import com.h2football.module.competition.domain.model.*;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/competition")
public class CompetitionStructureController {
  private final CompetitionStructureApplicationService service;
  public CompetitionStructureController(CompetitionStructureApplicationService service) {
    this.service = service;
  }

  @PostMapping("/seasons/{seasonId}/stages")
  @ResponseStatus(HttpStatus.CREATED)
  public CompetitionStage createStage(@PathVariable Long seasonId, @RequestBody StageRequest request) {
    return service.createStage(seasonId, request.code(), request.name(), request.type(),
        request.displayOrder(), request.startDate(), request.endDate());
  }
  @GetMapping("/seasons/{seasonId}/stages")
  public List<CompetitionStage> findStages(@PathVariable Long seasonId) {
    return service.findStages(seasonId);
  }
  @PostMapping("/stages/{stageId}/rounds")
  @ResponseStatus(HttpStatus.CREATED)
  public CompetitionRound createRound(@PathVariable Long stageId, @RequestBody RoundRequest request) {
    return service.createRound(stageId, request.code(), request.name(), request.roundNumber(),
        request.startDate(), request.endDate());
  }
  @GetMapping("/stages/{stageId}/rounds")
  public List<CompetitionRound> findRounds(@PathVariable Long stageId) {
    return service.findRounds(stageId);
  }
  @PostMapping("/stages/{stageId}/groups")
  @ResponseStatus(HttpStatus.CREATED)
  public CompetitionGroup createGroup(@PathVariable Long stageId, @RequestBody GroupRequest request) {
    return service.createGroup(stageId, request.code(), request.name(), request.displayOrder());
  }
  @GetMapping("/stages/{stageId}/groups")
  public List<CompetitionGroup> findGroups(@PathVariable Long stageId) {
    return service.findGroups(stageId);
  }

  public record StageRequest(String code, String name, CompetitionStageType type, int displayOrder,
      LocalDate startDate, LocalDate endDate) {}
  public record RoundRequest(String code, String name, int roundNumber,
      LocalDate startDate, LocalDate endDate) {}
  public record GroupRequest(String code, String name, int displayOrder) {}
}
