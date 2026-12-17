package com.h2football.module.provider.sofascore.client;

import com.h2football.module.provider.sofascore.SofaScoreProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/** Tracks SofaScore transport health and protects the provider with a small circuit breaker. */
@Component
public class SofaScoreProviderResilience {
  private static final String PROVIDER = "sofascore";
  private static final int CLOSED = 0;
  private static final int OPEN = 1;
  private static final int HALF_OPEN = 2;

  private final SofaScoreProperties properties;
  private final MeterRegistry meterRegistry;
  private final AtomicInteger circuitState = new AtomicInteger(CLOSED);
  private final Object circuitLock = new Object();
  private int consecutiveFailures;
  private long openedAtMillis;
  private boolean halfOpenProbeInFlight;

  public SofaScoreProviderResilience(
      SofaScoreProperties properties, MeterRegistry meterRegistry) {
    this.properties = properties;
    this.meterRegistry = meterRegistry;
    Gauge.builder("h2.sofascore.circuit.state", circuitState, AtomicInteger::get)
        .description("SofaScore circuit state: 0 closed, 1 open, 2 half-open")
        .tag("provider", PROVIDER)
        .register(meterRegistry);
  }

  public <T> T execute(Supplier<T> operation) {
    acquirePermission();
    Timer.Sample sample = Timer.start(meterRegistry);
    try {
      T result = operation.get();
      recordResult(result);
      return result;
    } catch (RuntimeException exception) {
      recordFailure();
      throw exception;
    } finally {
      sample.stop(
          Timer.builder("h2.sofascore.request.duration")
              .description("Time spent retrieving a SofaScore API response")
              .tag("provider", PROVIDER)
              .register(meterRegistry));
    }
  }

  public void recordRetry() {
    Counter.builder("h2.sofascore.retries")
        .description("Number of additional SofaScore transport attempts")
        .tag("provider", PROVIDER)
        .register(meterRegistry)
        .increment();
  }

  private void recordResult(Object value) {
    if (!(value instanceof SofaScoreSession.SofaScoreApiResponse response)) {
      recordSuccess();
      return;
    }
    int status = response.status();
    if (status == 429 || (status >= 500 && status < 600)) {
      recordFailure();
    } else if (status >= 200 && status < 300) {
      recordSuccess();
    } else {
      incrementRequestCounter("client_error");
      releaseCircuitAfterReachableResponse();
    }
  }

  private void recordSuccess() {
    incrementRequestCounter("success");
    synchronized (circuitLock) {
      consecutiveFailures = 0;
      halfOpenProbeInFlight = false;
      circuitState.set(CLOSED);
    }
  }

  private void releaseCircuitAfterReachableResponse() {
    synchronized (circuitLock) {
      if (circuitState.get() == HALF_OPEN) {
        consecutiveFailures = 0;
        halfOpenProbeInFlight = false;
        circuitState.set(CLOSED);
      }
    }
  }

  private void recordFailure() {
    incrementRequestCounter("failure");
    synchronized (circuitLock) {
      consecutiveFailures++;
      halfOpenProbeInFlight = false;
      int threshold = Math.max(1, properties.getCircuitBreakerFailureThreshold());
      if (circuitState.get() == HALF_OPEN || consecutiveFailures >= threshold) {
        circuitState.set(OPEN);
        openedAtMillis = System.currentTimeMillis();
      }
    }
  }

  private void incrementRequestCounter(String outcome) {
    Counter.builder("h2.sofascore.requests")
        .description("SofaScore API request outcomes")
        .tag("provider", PROVIDER)
        .tag("outcome", outcome)
        .register(meterRegistry)
        .increment();
  }

  private void acquirePermission() {
    synchronized (circuitLock) {
      int state = circuitState.get();
      if (state == CLOSED) return;
      long openDuration = Math.max(0, properties.getCircuitBreakerOpenDurationMillis());
      long elapsed = System.currentTimeMillis() - openedAtMillis;
      if (state == OPEN && elapsed >= openDuration) {
        circuitState.set(HALF_OPEN);
        state = HALF_OPEN;
      }
      if (state == HALF_OPEN && !halfOpenProbeInFlight) {
        halfOpenProbeInFlight = true;
        return;
      }
      long retryAfter = Math.max(0, openDuration - elapsed);
      throw new SofaScoreCircuitOpenException(retryAfter);
    }
  }
}
