package com.h2football.module.analytics.domain;

import static org.junit.jupiter.api.Assertions.*;
import com.h2football.module.analytics.domain.model.ModelPromotionApproval;
import com.h2football.module.analytics.domain.model.ModelPromotionApprovalStatus;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ModelPromotionApprovalTest {
  private final Instant now = Instant.parse("2026-12-22T10:00:00Z");

  @Test
  void requiresIndependentReviewerAndCompletesOnlyApprovedRequest() {
    ModelPromotionApproval approval = new ModelPromotionApproval(
        Provider.SOFASCORE, "model-v2", 10L, 30, "requester", "validated challenger", now);

    assertThrows(IllegalArgumentException.class,
        () -> approval.approve("requester", "looks good", now));
    approval.approve("reviewer", "independent review passed", now);
    assertEquals(ModelPromotionApprovalStatus.APPROVED, approval.getStatus());
    assertThrows(IllegalStateException.class, () -> approval.approve("another", "again", now));

    approval.complete(now.plusSeconds(1));
    assertEquals(ModelPromotionApprovalStatus.COMPLETED, approval.getStatus());
    assertThrows(IllegalStateException.class, () -> approval.complete(now.plusSeconds(2)));
  }

  @Test
  void rejectedRequestCannotBeExecutedOrReviewedAgain() {
    ModelPromotionApproval approval = new ModelPromotionApproval(
        Provider.SOFASCORE, "model-v2", 10L, 30, "requester", "candidate review", now);
    approval.reject("reviewer", "insufficient evidence", now);
    assertEquals(ModelPromotionApprovalStatus.REJECTED, approval.getStatus());
    assertThrows(IllegalStateException.class, () -> approval.complete(now.plusSeconds(1)));
    assertThrows(IllegalStateException.class,
        () -> approval.approve("second-reviewer", "changed mind", now.plusSeconds(1)));
  }

  @Test
  void validatesPromotionRequestMetadata() {
    assertThrows(IllegalArgumentException.class,
        () -> new ModelPromotionApproval(Provider.SOFASCORE, "v1", 1L, 1,
            "requester", "reason", now));
    assertThrows(IllegalArgumentException.class,
        () -> new ModelPromotionApproval(Provider.SOFASCORE, " ", 1L, 10,
            "requester", "reason", now));
  }
}
