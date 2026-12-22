package com.h2football.module.publication.infrastructure;

import com.h2football.module.publication.application.PublicationChannelAdapter;
import com.h2football.module.publication.application.PublicationContent;
import com.h2football.module.publication.application.PublicationDeliveryResult;
import com.h2football.module.publication.application.PublicationPlatform;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * YouTube Data API videos.insert requires OAuth authorization and a video asset. This adapter
 * remains gated until the application has a media upload pipeline and a complete OAuth flow.
 */
@Component
public class YouTubePublicationAdapter implements PublicationChannelAdapter {
  public YouTubePublicationAdapter(
      @Value("${app.social.youtube.client-id:}") String clientId,
      @Value("${app.social.youtube.client-secret:}") String clientSecret,
      @Value("${app.social.youtube.refresh-token:}") String refreshToken,
      @Value("${app.social.youtube.media-pipeline-enabled:false}") boolean mediaPipelineEnabled) {}

  @Override
  public PublicationPlatform platform() {
    return PublicationPlatform.YOUTUBE;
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
        "YOUTUBE_MEDIA_PIPELINE_REQUIRED",
        "YouTube upload requires OAuth authorization and a configured video media upload pipeline");
  }
}
