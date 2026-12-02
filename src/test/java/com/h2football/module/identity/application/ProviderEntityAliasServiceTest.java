package com.h2football.module.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.domain.model.AliasType;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ProviderEntityAlias;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.identity.domain.repository.ProviderEntityAliasRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ProviderEntityAliasServiceTest {
  private final ProviderEntityAliasRepository repository =
      mock(ProviderEntityAliasRepository.class);
  private final ProviderEntityAliasService service = new ProviderEntityAliasService(repository);

  @Test
  void registersProviderSlugUsingNormalizedValue() {
    ExternalIdentity identity =
        mock(ExternalIdentity.class);
    when(identity.getId()).thenReturn(50L);
    when(repository.findByExternalIdentityIdAndAliasTypeAndNormalizedValue(
        50L, AliasType.SLUG, "premier league")).thenReturn(Optional.empty());
    when(repository.save(any(ProviderEntityAlias.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ProviderEntityAlias result =
        service.register(identity, AliasType.SLUG, "Premier League", "en", true);

    assertThat(result.getNormalizedValue()).isEqualTo("premier league");
    assertThat(result.isPrimary()).isTrue();
  }
}
