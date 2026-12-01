package com.h2football.module.ingestion.scheduling;

import com.h2football.module.ingestion.application.SofaScoreMasterDataIngestionService;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.quartz.QuartzJobBean;

/** Quartz adapter for importing all teams participating in one SofaScore season. */
@DisallowConcurrentExecution
public class SofaScoreTeamSyncJob extends QuartzJobBean {
  public static final String TOURNAMENT_ID = "tournamentId";
  public static final String SOFA_SEASON_ID = "sofaSeasonId";

  private static final Logger log = LoggerFactory.getLogger(SofaScoreTeamSyncJob.class);

  private final SofaScoreMasterDataIngestionService ingestionService;

  public SofaScoreTeamSyncJob(SofaScoreMasterDataIngestionService ingestionService) {
    this.ingestionService = ingestionService;
  }

  @Override
  protected void executeInternal(JobExecutionContext context) throws JobExecutionException {
    var parameters = context.getMergedJobDataMap();
    long tournamentId = parameters.getLongValue(TOURNAMENT_ID);
    long sofaSeasonId = parameters.getLongValue(SOFA_SEASON_ID);
    if (tournamentId <= 0 || sofaSeasonId <= 0) {
      throw new JobExecutionException("SofaScore team synchronization identifiers must be positive");
    }

    try {
      var result = ingestionService.syncTeams(tournamentId, sofaSeasonId);
      log.info(
          "Completed SofaScore team synchronization: tournamentId={}, sofaSeasonId={}, discovered={}, imported={}, skipped={}, warnings={}",
          tournamentId,
          sofaSeasonId,
          result.discoveredTeams(),
          result.importedTeams(),
          result.skippedTeams(),
          result.warnings().size());
    } catch (RuntimeException exception) {
      log.error(
          "SofaScore team synchronization failed: tournamentId={}, sofaSeasonId={}",
          tournamentId,
          sofaSeasonId,
          exception);
      throw new JobExecutionException("SofaScore team synchronization failed", exception, false);
    }
  }
}
