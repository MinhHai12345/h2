package com.h2football.module.publication.infrastructure;

import com.h2football.module.publication.application.PublicationChannelAdapter;
import com.h2football.module.publication.application.PublicationContent;
import com.h2football.module.publication.application.PublicationDeliveryResult;
import com.h2football.module.publication.application.PublicationPlatform;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * TikTok direct publishing requires approved Content Posting API scopes, creator authorization,
 * creator-info/consent handling and a configured media source.
 */
@Component
public class TikTokPublicationAdapter implements PublicationChannelAdapter {
  public TikTokPublicationAdapter(
      @Value("${app.social.tiktok.client-key:}") String clientKey,
      @Value("${app.social.tiktok.client-secret:}") String clientSecret,
      @Value("${app.social.tiktok.media-source-enabled:false}") boolean mediaSourceEnabled,
      @Value("${app.social.tiktok.direct-post-enabled:false}") boolean directPostEnabled) {}

  @Override
  public PublicationPlatform platform() {
    return PublicationPlatform.TIKTOK;
  }

  @Override
  public boolean isConfigured() {
    return false;
  }

  @Override
  public PublicationDeliveryResult publish(String destination, PublicationContent content) {
    return new PublicationDeliveryResult(
        PublicationDeliveryResult.Outcome.UNSUPPORTED,
        null,
        null,
        "TIKTOK_CONTENT_POSTING_GATE",
        "TikTok direct publishing requires approved API scopes, creator authorization and a configured media source");
  }
}
