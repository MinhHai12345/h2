package com.h2football.module.workflow.application;

import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Component;

@Component
public class WorkflowLeaseHeartbeat {
  private final WorkflowCheckpointService checkpoints;
  private final ScheduledExecutorService scheduler;

  public WorkflowLeaseHeartbeat(WorkflowCheckpointService checkpoints) {
    this.checkpoints = checkpoints;
    ThreadFactory threadFactory =
        task -> {
          Thread thread = new Thread(task, "workflow-lease-heartbeat");
          thread.setDaemon(true);
          return thread;
        };
    this.scheduler = Executors.newScheduledThreadPool(2, threadFactory);
  }

  public <T> T execute(Long runId, String owner, Duration leaseDuration, Callable<T> stage)
      throws Exception {
    if (leaseDuration == null || leaseDuration.isZero() || leaseDuration.isNegative()) {
      throw new IllegalArgumentException("Lease duration must be positive");
    }
    long intervalMillis = Math.max(1L, leaseDuration.toMillis() / 3L);
    AtomicReference<RuntimeException> renewalFailure = new AtomicReference<>();
    ScheduledFuture<?> heartbeat =
        scheduler.scheduleAtFixedRate(
            () -> {
              try {
                checkpoints.renewLease(runId, owner, leaseDuration);
              } catch (RuntimeException exception) {
                renewalFailure.compareAndSet(null, exception);
              }
            },
            intervalMillis,
            intervalMillis,
            TimeUnit.MILLISECONDS);
    try {
      T result = stage.call();
      RuntimeException failure = renewalFailure.get();
      if (failure != null) {
        throw new IllegalStateException(
            "Workflow lease renewal failed while the stage was running", failure);
      }
      return result;
    } finally {
      heartbeat.cancel(false);
    }
  }

  @PreDestroy
  public void shutdown() {
    scheduler.shutdownNow();
  }
}
