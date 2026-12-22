package com.h2football.module.provider.sofascore.client;

/** Raised when the SofaScore provider circuit is open and requests are temporarily blocked. */
public class SofaScoreCircuitOpenException extends SofaScoreFetchException {
  public SofaScoreCircuitOpenException(long retryAfterMillis) {
    super(
        "SofaScore provider circuit is open; retry after approximately "
            + retryAfterMillis
            + " ms");
  }
}
