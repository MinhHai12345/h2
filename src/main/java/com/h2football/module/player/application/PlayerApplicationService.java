package com.h2football.module.player.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.player.domain.model.Player;
import com.h2football.module.player.domain.repository.PlayerRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PlayerApplicationService {
  private final PlayerRepository players;
  private final ExternalIdentityService identities;

  public PlayerApplicationService(PlayerRepository players, ExternalIdentityService identities) {
    this.players = players;
    this.identities = identities;
  }

  public Long upsertFromProvider(Provider provider, String externalId, PlayerInput input) {
    if (provider == null || externalId == null || externalId.isBlank())
      throw new IllegalArgumentException("provider and externalId are required");
    if (input == null) throw new IllegalArgumentException("Player input is required");

    Long canonicalId =
        identities.findCanonicalId(ResourceType.PLAYER, provider, externalId).orElse(null);
    if (canonicalId != null) {
      Player existing =
          players
              .findById(canonicalId)
              .orElseThrow(
                  () ->
                      new IllegalStateException(
                          "Player identity references missing canonical ID " + canonicalId));
      existing.updateProfile(input.name(), input.shortName(), input.slug(), input.position());
      updateProviderDetails(existing, input);
      return existing.getId();
    }

    Player canonical = new Player(input.name(), input.shortName(), input.slug(), input.position());
    updateProviderDetails(canonical, input);
    canonical = players.save(canonical);
    identities.register(ResourceType.PLAYER, provider, externalId.trim(), canonical.getId());
    return canonical.getId();
  }

  private static void updateProviderDetails(Player player, PlayerInput input) {
    player.updateProviderDetails(
        input.firstName(),
        input.lastName(),
        input.dateOfBirth(),
        input.heightCm(),
        input.weightKg(),
        input.preferredFoot(),
        input.nationality(),
        input.position(),
        input.secondaryPosition(),
        input.photoUrl());
  }

  public record PlayerInput(
      String name,
      String shortName,
      String slug,
      String position,
      String photoUrl,
      String firstName,
      String lastName,
      LocalDate dateOfBirth,
      Integer heightCm,
      BigDecimal weightKg,
      String preferredFoot,
      String nationality,
      String secondaryPosition) {
    public PlayerInput(String name, String shortName, String slug, String position) {
      this(name, shortName, slug, position, null, null, null, null, null, null, null, null, null);
    }

    public PlayerInput(
        String name, String shortName, String slug, String position, String photoUrl) {
      this(
          name, shortName, slug, position, photoUrl, null, null, null, null, null, null, null,
          null);
    }
  }
}
