package com.h2football.module.publication.application;

import com.h2football.module.publication.domain.model.Publication;
import org.springframework.stereotype.Service;

@Service
public class PublicationReconciliationService {
  private final PublicationStateService state;

  public PublicationReconciliationService(PublicationStateService state) {
    this.state = state;
  }

  public Publication confirmDelivered(
      Long publicationId,
      PublicationPlatform platform,
      String externalPostId,
      String operator,
      String note) {
    if (platform == null || externalPostId == null || externalPostId.isBlank()) {
      throw new IllegalArgumentException("Platform and external post id are required");
    }
    return state.reconcileExternalPublished(
        publicationId, platform, externalPostId, operator, note);
  }

  public Publication confirmNotDelivered(Long publicationId, String operator, String reason) {
    return state.reconcileNotDelivered(publicationId, operator, reason);
  }
}
