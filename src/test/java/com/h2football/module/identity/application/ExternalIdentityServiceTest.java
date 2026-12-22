package com.h2football.module.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.identity.domain.repository.ExternalIdentityRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class ExternalIdentityServiceTest {
  private final ExternalIdentityRepository repository = mock(ExternalIdentityRepository.class);
  private final ExternalIdentityService service = new ExternalIdentityService(repository);

  @Test
  void resolvesProviderExternalIdFromCanonicalId() {
    when(repository.findAllByResourceTypeAndProviderAndCanonicalId(
            ResourceType.SEASON, Provider.SOFASCORE, 42L))
        .thenReturn(
            java.util.List.of(
                new ExternalIdentity(ResourceType.SEASON, Provider.SOFASCORE, "52186", 42L)));

    assertThat(service.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 42L))
        .contains("52186");
  }

  @Test
  void findsExternalIdentityWithItsProviderMetadata() {
    ExternalIdentity identity =
        new ExternalIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, "17", 42L);
    identity.updateSlugs("premier-league", "england");
    when(repository.findAllByResourceTypeAndProviderAndCanonicalId(
            ResourceType.LEAGUE, Provider.SOFASCORE, 42L))
        .thenReturn(java.util.List.of(identity));

    assertThat(service.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 42L))
        .get()
        .extracting(ExternalIdentity::getSlug, ExternalIdentity::getCategorySlug)
        .containsExactly("premier-league", "england");
  }

  @Test
  void rejectsAmbiguousProviderExternalIdsForCanonicalId() {
    when(repository.findAllByResourceTypeAndProviderAndCanonicalId(
            ResourceType.TEAM, Provider.SOFASCORE, 42L))
        .thenReturn(
            java.util.List.of(
                new ExternalIdentity(ResourceType.TEAM, Provider.SOFASCORE, "100", 42L),
                new ExternalIdentity(ResourceType.TEAM, Provider.SOFASCORE, "101", 42L)));

    assertThatThrownBy(
            () -> service.findExternalId(ResourceType.TEAM, Provider.SOFASCORE, 42L))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Multiple external identities");
  }

  @Test
  void registersAndReusesSameProviderMapping() {
    ExternalIdentity existing =
        new ExternalIdentity(ResourceType.TEAM, Provider.SOFASCORE, "42", 200L);
    when(repository.findByResourceTypeAndProviderAndExternalId(
            ResourceType.TEAM, Provider.SOFASCORE, "42"))
        .thenReturn(Optional.of(existing));

    ExternalIdentity result = service.register(ResourceType.TEAM, Provider.SOFASCORE, "42", 200L);

    assertThat(result.getCanonicalId()).isEqualTo(200L);
    verify(repository, never()).save(any());
  }

  @Test
  void updatesLeagueSlugsWithoutErasingExistingValuesWhenPayloadIsBlank() {
    ExternalIdentity existing =
        new ExternalIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, "17", 200L);
    existing.updateSlugs("premier-league", "england");
    when(repository.findByResourceTypeAndProviderAndExternalId(
            ResourceType.LEAGUE, Provider.SOFASCORE, "17"))
        .thenReturn(Optional.of(existing));

    service.updateProviderSlugs(
        ResourceType.LEAGUE, Provider.SOFASCORE, "17", null, " ");

    assertThat(existing.getSlug()).isEqualTo("premier-league");
    assertThat(existing.getCategorySlug()).isEqualTo("england");
  }

  @Test
  void rejectsMappingOneExternalResourceToDifferentCanonicalRecords() {
    when(repository.findByResourceTypeAndProviderAndExternalId(
            ResourceType.MATCH, Provider.SOFASCORE, "match-1"))
        .thenReturn(
            Optional.of(
                new ExternalIdentity(ResourceType.MATCH, Provider.SOFASCORE, "match-1", 500L)));

    assertThatThrownBy(
            () -> service.register(ResourceType.MATCH, Provider.SOFASCORE, "match-1", 501L))
        .isInstanceOf(ExternalIdentityConflictException.class);
  }

  @Test
  void reusesIdentityWhenConcurrentRegistrationWinsWithSameCanonicalMapping() {
    ExternalIdentityRegistrationService registrations =
        mock(ExternalIdentityRegistrationService.class);
    ExternalIdentityService concurrentSafeService =
        new ExternalIdentityService(repository, null, registrations);
    ExternalIdentity existing =
        new ExternalIdentity(ResourceType.MATCH, Provider.SOFASCORE, "match-race", 700L);
    when(repository.findByResourceTypeAndProviderAndExternalId(
            ResourceType.MATCH, Provider.SOFASCORE, "match-race"))
        .thenReturn(Optional.empty());
    when(registrations.insert(any(ExternalIdentity.class)))
        .thenThrow(new DataIntegrityViolationException("unique identity key"));
    when(registrations.findBySource(
            ResourceType.MATCH, Provider.SOFASCORE, "match-race"))
        .thenReturn(Optional.of(existing));

    ExternalIdentity result =
        concurrentSafeService.register(
            ResourceType.MATCH, Provider.SOFASCORE, "match-race", 700L);

    assertThat(result).isSameAs(existing);
    verify(registrations).insert(any(ExternalIdentity.class));
  }

  @Test
  void rejectsConcurrentRegistrationWhenWinnerUsesDifferentCanonicalMapping() {
    ExternalIdentityRegistrationService registrations =
        mock(ExternalIdentityRegistrationService.class);
    ExternalIdentityService concurrentSafeService =
        new ExternalIdentityService(repository, null, registrations);
    ExternalIdentity existing =
        new ExternalIdentity(ResourceType.MATCH, Provider.SOFASCORE, "match-race", 700L);
    when(repository.findByResourceTypeAndProviderAndExternalId(
            ResourceType.MATCH, Provider.SOFASCORE, "match-race"))
        .thenReturn(Optional.empty());
    when(registrations.insert(any(ExternalIdentity.class)))
        .thenThrow(new DataIntegrityViolationException("unique identity key"));
    when(registrations.findBySource(
            ResourceType.MATCH, Provider.SOFASCORE, "match-race"))
        .thenReturn(Optional.of(existing));

    assertThatThrownBy(
            () ->
                concurrentSafeService.register(
                    ResourceType.MATCH, Provider.SOFASCORE, "match-race", 701L))
        .isInstanceOf(ExternalIdentityConflictException.class)
        .hasMessageContaining("700")
        .hasMessageContaining("701");
  }

  @Test
  void allowsDifferentProvidersToResolveToSameCanonicalRecord() {
    when(repository.save(any(ExternalIdentity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ExternalIdentity sofascore =
        service.register(ResourceType.TEAM, Provider.SOFASCORE, "42", 200L);
    ExternalIdentity footballData =
        service.register(ResourceType.TEAM, Provider.FOOTBALL_DATA, "65", 200L);

    assertThat(sofascore.getCanonicalId()).isEqualTo(footballData.getCanonicalId());
    verify(repository, times(2)).save(any(ExternalIdentity.class));
  }
}
