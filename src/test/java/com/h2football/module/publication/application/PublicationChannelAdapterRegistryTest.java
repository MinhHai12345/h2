package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;

class PublicationChannelAdapterRegistryTest {
  @Test
  void exposesCapabilitiesForEveryPlatformWithoutLeakingCredentials() {
    PublicationChannelAdapter telegram = mock(PublicationChannelAdapter.class);
    PublicationChannelAdapter facebook = mock(PublicationChannelAdapter.class);
    when(telegram.platform()).thenReturn(PublicationPlatform.TELEGRAM);
    when(telegram.isConfigured()).thenReturn(true);
    when(facebook.platform()).thenReturn(PublicationPlatform.FACEBOOK);
    when(facebook.isConfigured()).thenReturn(false);

    PublicationChannelAdapterRegistry registry =
        new PublicationChannelAdapterRegistry(List.of(telegram, facebook));

    assertThat(registry.capabilities())
        .containsEntry(PublicationPlatform.TELEGRAM, true)
        .containsEntry(PublicationPlatform.FACEBOOK, false)
        .containsEntry(PublicationPlatform.YOUTUBE, false)
        .containsEntry(PublicationPlatform.TIKTOK, false);
  }

  @Test
  void rejectsDuplicateAdaptersForTheSamePlatform() {
    PublicationChannelAdapter first = mock(PublicationChannelAdapter.class);
    PublicationChannelAdapter second = mock(PublicationChannelAdapter.class);
    when(first.platform()).thenReturn(PublicationPlatform.FACEBOOK);
    when(second.platform()).thenReturn(PublicationPlatform.FACEBOOK);

    assertThatThrownBy(
            () -> new PublicationChannelAdapterRegistry(List.of(first, second)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Duplicate publication adapter");
  }
}
