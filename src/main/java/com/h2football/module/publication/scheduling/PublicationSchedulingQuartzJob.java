package com.h2football.module.publication.scheduling;

import com.h2football.module.publication.application.MultiPlatformPublicationService;
import com.h2football.module.publication.application.PublicationApplicationService;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.quartz.QuartzJobBean;

/** Dispatches due scheduled publications and bounded safe retries. */
@DisallowConcurrentExecution
public class PublicationSchedulingQuartzJob extends QuartzJobBean {
  private static final Logger log =
      LoggerFactory.getLogger(PublicationSchedulingQuartzJob.class);

  private final PublicationApplicationService publications;
  private final MultiPlatformPublicationService multiPlatform;

  @Autowired
  public PublicationSchedulingQuartzJob(
      PublicationApplicationService publications,
      MultiPlatformPublicationService multiPlatform) {
    this.publications = publications;
    this.multiPlatform = multiPlatform;
  }

  @Override
  protected void executeInternal(JobExecutionContext context) throws JobExecutionException {
    try {
      int scheduled = publications.publishDueScheduled(100);
      int retried = multiPlatform.publishDueRetries(100);
      log.info(
          "Publication batch processed: scheduledCompleted={}, retriesProcessed={}",
          scheduled,
          retried);
    } catch (RuntimeException exception) {
      throw new JobExecutionException("Publication scheduling batch failed", exception, false);
    }
  }
}
