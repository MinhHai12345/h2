package com.h2football.module.publication.application;
import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
class DefaultChannelContentFormatterTest {
  private final DefaultChannelContentFormatter formatter = new DefaultChannelContentFormatter();
  private final PublicationContent content = new PublicationContent("Home vs Away", "Expected goals analysis", null);
  @Test void formatsLongFormChannelsWithTitleAndBody() {
    assertThat(formatter.format(PublicationPlatform.FACEBOOK, content))
        .isEqualTo("Home vs Away\n\nExpected goals analysis");
    assertThat(formatter.format(PublicationPlatform.TELEGRAM, content))
        .isEqualTo("Home vs Away\n\nExpected goals analysis");
  }
  @Test void formatsVideoChannelsAsConciseTitles() {
    assertThat(formatter.format(PublicationPlatform.YOUTUBE, content)).isEqualTo("Home vs Away");
    assertThat(formatter.format(PublicationPlatform.TIKTOK, content)).isEqualTo("Home vs Away");
  }
}
