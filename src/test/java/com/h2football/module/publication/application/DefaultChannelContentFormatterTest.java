package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class DefaultChannelContentFormatterTest {
  private final DefaultChannelContentFormatter formatter = new DefaultChannelContentFormatter();
  private final PublicationContent content =
      new PublicationContent(" Home vs Away\r\n", "Expected goals analysis\r\n", null);

  @Test
  void formatsLongFormChannelsWithNormalizedTitleAndBody() {
    assertThat(formatter.format(PublicationPlatform.FACEBOOK, content))
        .isEqualTo("Home vs Away\n\nExpected goals analysis");
    assertThat(formatter.format(PublicationPlatform.TELEGRAM, content))
        .isEqualTo("Home vs Away\n\nExpected goals analysis");
  }

  @Test
  void formatsVideoChannelsAsTitlesOnly() {
    assertThat(formatter.format(PublicationPlatform.YOUTUBE, content)).isEqualTo("Home vs Away");
    assertThat(formatter.format(PublicationPlatform.TIKTOK, content)).isEqualTo("Home vs Away");
  }

  @Test
  void rejectsTelegramMessagesOverBotApiLimitWithoutTruncatingThem() {
    PublicationContent oversized =
        new PublicationContent("Title", "x".repeat(4100), null);

    assertThatIllegalArgumentException()
        .isThrownBy(() -> formatter.format(PublicationPlatform.TELEGRAM, oversized))
        .withMessageContaining("4096-character");
  }
}
