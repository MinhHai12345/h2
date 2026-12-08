package com.h2football.module.publication.scheduling;

import com.h2football.module.publication.application.PublicationApplicationService;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.quartz.QuartzJobBean;

/** Processes due approved content publications in bounded batches. */
@DisallowConcurrentExecution
public class PublicationSchedulingQuartzJob extends QuartzJobBean {
  private static final Logger log =
      LoggerFactory.getLogger(PublicationSchedulingQuartzJob.class);

  private final PublicationApplicationService publications;

  public PublicationSchedulingQuartzJob(PublicationApplicationService publications) {
    this.publications = publications;
  }

  @Override
  protected void executeInternal(JobExecutionContext context) throws JobExecutionException {
    try {
      int completed = publications.publishDueScheduled(100);
      log.info("Scheduled publication batch processed: completed={}", completed);
    } catch (RuntimeException exception) {
      throw new JobExecutionException("Scheduled publication batch failed", exception, false);
    }
  }
}
