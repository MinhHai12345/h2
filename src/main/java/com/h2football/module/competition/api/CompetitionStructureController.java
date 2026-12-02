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
  public StageResponse createStage(
      @PathVariable Long seasonId, @RequestBody StageRequest request) {
    return map(service.createStage(
        seasonId, request.code(), request.name(), request.type(),
        request.displayOrder(), request.startDate(), request.endDate()));
  }

  @GetMapping("/seasons/{seasonId}/stages")
  public List<StageResponse> findStages(@PathVariable Long seasonId) {
    return service.findStages(seasonId).stream().map(this::map).toList();
  }

  @PostMapping("/stages/{stageId}/rounds")
  @ResponseStatus(HttpStatus.CREATED)
  public RoundResponse createRound(
      @PathVariable Long stageId, @RequestBody RoundRequest request) {
    return map(service.createRound(
        stageId, request.code(), request.name(), request.roundNumber(),
        request.startDate(), request.endDate()));
  }

  @GetMapping("/stages/{stageId}/rounds")
  public List<RoundResponse> findRounds(@PathVariable Long stageId) {
    return service.findRounds(stageId).stream().map(this::map).toList();
  }

  @PostMapping("/stages/{stageId}/groups")
  @ResponseStatus(HttpStatus.CREATED)
  public GroupResponse createGroup(
      @PathVariable Long stageId, @RequestBody GroupRequest request) {
    return map(service.createGroup(
        stageId, request.code(), request.name(), request.displayOrder()));
  }

  @GetMapping("/stages/{stageId}/groups")
  public List<GroupResponse> findGroups(@PathVariable Long stageId) {
    return service.findGroups(stageId).stream().map(this::map).toList();
  }

  private StageResponse map(CompetitionStage stage) {
    return new StageResponse(
        stage.getId(), stage.getSeason().getId(), stage.getCode(), stage.getName(),
        stage.getType(), stage.getDisplayOrder(), stage.getStartDate(), stage.getEndDate());
  }

  private RoundResponse map(CompetitionRound round) {
    return new RoundResponse(
        round.getId(), round.getStage().getId(), round.getCode(), round.getName(),
        round.getRoundNumber(), round.getStartDate(), round.getEndDate());
  }

  private GroupResponse map(CompetitionGroup group) {
    return new GroupResponse(
        group.getId(), group.getStage().getId(), group.getCode(), group.getName(),
        group.getDisplayOrder());
  }

  public record StageRequest(
      String code, String name, CompetitionStageType type, int displayOrder,
      LocalDate startDate, LocalDate endDate) {}

  public record RoundRequest(
      String code, String name, int roundNumber, LocalDate startDate, LocalDate endDate) {}

  public record GroupRequest(String code, String name, int displayOrder) {}

  public record StageResponse(
      Long id, Long seasonId, String code, String name, CompetitionStageType type,
      int displayOrder, LocalDate startDate, LocalDate endDate) {}

  public record RoundResponse(
      Long id, Long stageId, String code, String name, int roundNumber,
      LocalDate startDate, LocalDate endDate) {}

  public record GroupResponse(
      Long id, Long stageId, String code, String name, int displayOrder) {}
}
