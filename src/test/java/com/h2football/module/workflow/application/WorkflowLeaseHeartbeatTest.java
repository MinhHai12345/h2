package com.h2football.module.workflow.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class WorkflowLeaseHeartbeatTest {
  @Mock private WorkflowCheckpointService checkpoints;

  @Test
  void shouldRenewLeaseWhileStageIsRunning() throws Exception {
    WorkflowLeaseHeartbeat heartbeat = new WorkflowLeaseHeartbeat(checkpoints);
    try {
      String result =
          heartbeat.execute(
              17L,
              "worker-1",
              Duration.ofMillis(90),
              () -> {
                Thread.sleep(180);
                return "completed";
              });

      assertThat(result).isEqualTo("completed");
      verify(checkpoints, timeout(500).atLeastOnce())
          .renewLease(17L, "worker-1", Duration.ofMillis(90));
    } finally {
      heartbeat.shutdown();
    }
  }

  @Test
  void shouldRejectStageResultWhenLeaseRenewalFails() throws Exception {
    WorkflowLeaseHeartbeat heartbeat = new WorkflowLeaseHeartbeat(checkpoints);
    doThrow(new IllegalStateException("lease ownership lost"))
        .when(checkpoints)
        .renewLease(eq(17L), eq("worker-1"), eq(Duration.ofMillis(60)));
    try {
      assertThatThrownBy(
              () ->
                  heartbeat.execute(
                      17L,
                      "worker-1",
                      Duration.ofMillis(60),
                      () -> {
                        Thread.sleep(180);
                        return "must-not-be-checkpointed";
                      }))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("Workflow lease renewal failed");
    } finally {
      heartbeat.shutdown();
    }
  }

  @Test
  void shouldWaitForInFlightRenewalBeforeReturningStageResult() throws Exception {
    WorkflowLeaseHeartbeat heartbeat = new WorkflowLeaseHeartbeat(checkpoints);
    CountDownLatch renewalStarted = new CountDownLatch(1);
    CountDownLatch allowRenewalToFinish = new CountDownLatch(1);
    doAnswer(
            invocation -> {
              renewalStarted.countDown();
              assertThat(allowRenewalToFinish.await(1, TimeUnit.SECONDS)).isTrue();
              throw new IllegalStateException("lease ownership lost during renewal");
            })
        .when(checkpoints)
        .renewLease(eq(17L), eq("worker-1"), eq(Duration.ofMillis(60)));

    try {
      assertThatThrownBy(
              () ->
                  heartbeat.execute(
                      17L,
                      "worker-1",
                      Duration.ofMillis(60),
                      () -> {
                        assertThat(renewalStarted.await(1, TimeUnit.SECONDS)).isTrue();
                        Thread releaser =
                            new Thread(
                                () -> {
                                  try {
                                    Thread.sleep(30);
                                  } catch (InterruptedException exception) {
                                    Thread.currentThread().interrupt();
                                  }
                                  allowRenewalToFinish.countDown();
                                });
                        releaser.start();
                        return "must-not-be-checkpointed";
                      }))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("Workflow lease renewal failed");
    } finally {
      allowRenewalToFinish.countDown();
      heartbeat.shutdown();
    }
  }
}
