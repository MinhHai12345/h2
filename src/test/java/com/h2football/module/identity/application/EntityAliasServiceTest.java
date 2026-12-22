package com.h2football.module.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.domain.model.AliasType;
import com.h2football.module.identity.domain.model.EntityAlias;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.identity.domain.repository.EntityAliasRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EntityAliasServiceTest {
  private final EntityAliasRepository repository = mock(EntityAliasRepository.class);
  private final EntityAliasService service = new EntityAliasService(repository);

  @Test
  void reusesExistingNormalizedAlias() {
    EntityAlias existing =
        new EntityAlias(ResourceType.TEAM, 10L, AliasType.NAME, "Man Utd", "man utd", "en", false);
    when(repository.findByResourceTypeAndCanonicalIdAndAliasTypeAndNormalizedAlias(
            ResourceType.TEAM, 10L, AliasType.NAME, "man utd"))
        .thenReturn(Optional.of(existing));

    assertThat(service.register(ResourceType.TEAM, 10L, AliasType.NAME, " MAN UTD ", "en", false))
        .isSameAs(existing);
    verify(repository, never()).save(any());
  }

  @Test
  void refusesAmbiguousAliasResolution() {
    when(repository.findAllByResourceTypeAndAliasTypeAndNormalizedAlias(
            ResourceType.TEAM, AliasType.NAME, "united"))
        .thenReturn(
            List.of(
                new EntityAlias(
                    ResourceType.TEAM, 10L, AliasType.NAME, "United", "united", null, false),
                new EntityAlias(
                    ResourceType.TEAM, 11L, AliasType.NAME, "United", "united", null, false)));

    assertThatThrownBy(() -> service.resolve(ResourceType.TEAM, AliasType.NAME, "United"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Ambiguous");
  }
}
