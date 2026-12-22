package com.h2football.module.operations.api;

import com.h2football.module.operations.api.CronJobDtos.CronJobResponse;
import com.h2football.module.operations.api.CronJobDtos.TriggerRequest;
import com.h2football.module.operations.application.CronJobApplicationService;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/operations/cron-jobs")
public class CronJobController {
  private final CronJobApplicationService cronJobs;

  public CronJobController(CronJobApplicationService cronJobs) {
    this.cronJobs = cronJobs;
  }

  @GetMapping("/metadata")
  public ResponseEntity<?> metadata() {
    var metadata = cronJobs.getSchedulerMetadata();
    return ResponseEntity.ok(
        new SchedulerMetadataResponse(
            metadata.getSchedulerName(),
            metadata.getSchedulerInstanceId(),
            metadata.isStarted(),
            metadata.isInStandbyMode(),
            metadata.isShutdown(),
            metadata.getNumberOfJobsExecuted()));
  }

  @GetMapping
  public ResponseEntity<?> findAll() {
    return ResponseEntity.ok(cronJobs.findAll().stream().map(CronJobResponse::from).toList());
  }

  @GetMapping("/{id}")
  public ResponseEntity<?> get(@PathVariable Long id) {
    return ResponseEntity.ok(CronJobResponse.from(cronJobs.get(id)));
  }

  @PostMapping("/{id}/pause")
  public ResponseEntity<?> pause(@PathVariable Long id) {
    return ResponseEntity.ok(CronJobResponse.from(cronJobs.pause(id)));
  }

  @PostMapping("/{id}/resume")
  public ResponseEntity<?> resume(@PathVariable Long id) {
    return ResponseEntity.ok(CronJobResponse.from(cronJobs.resume(id)));
  }

  @PostMapping("/{id}/stop")
  public ResponseEntity<?> stop(@PathVariable Long id) {
    return ResponseEntity.ok(CronJobResponse.from(cronJobs.stop(id)));
  }

  @PostMapping("/{id}/start")
  public ResponseEntity<?> start(
      @PathVariable Long id, @RequestBody(required = false) TriggerRequest request) {
    Map<String, Long> parameters = new LinkedHashMap<>();
    if (request != null) {
      if (request.tournamentId() != null) parameters.put("tournamentId", request.tournamentId());
      if (request.sofaSeasonId() != null) parameters.put("sofaSeasonId", request.sofaSeasonId());
      if (request.canonicalSeasonId() != null)
        parameters.put("canonicalSeasonId", request.canonicalSeasonId());
    }
    return ResponseEntity.ok(CronJobResponse.from(cronJobs.triggerNow(id, parameters)));
  }

  @PatchMapping("/{id}/schedule")
  public ResponseEntity<?> updateSchedule(
      @PathVariable Long id, @RequestBody ScheduleRequest request) {
    return ResponseEntity.ok(
        CronJobResponse.from(cronJobs.updateSchedule(id, request.cronExpression())));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<?> delete(@PathVariable Long id) {
    cronJobs.delete(id);
    return ResponseEntity.noContent().build();
  }

  public record ScheduleRequest(String cronExpression) {}

  public record SchedulerMetadataResponse(
      String schedulerName,
      String instanceId,
      boolean started,
      boolean inStandbyMode,
      boolean shutdown,
      int executedJobCount) {}
}
