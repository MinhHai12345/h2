package com.h2football.module.publication.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.h2football.module.publication.domain.model.EditorialStrategyProfile;
import com.h2football.module.publication.domain.model.EditorialStrategyProfileStatus;
import com.h2football.module.publication.domain.repository.EditorialStrategyProfileRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EditorialStrategyProfileService {
  private final ContentPerformanceFeedbackService feedback;
  private final EditorialStrategyProfileRepository profiles;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public EditorialStrategyProfileService(
      ContentPerformanceFeedbackService feedback,
      EditorialStrategyProfileRepository profiles,
      ObjectMapper objectMapper,
      Clock clock) {
    this.feedback = feedback;
    this.profiles = profiles;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  @Transactional
  public ProfileResponse create(Instant from, Instant to) {
    ContentPerformanceFeedbackService.FeedbackBrief brief = feedback.generate(from, to);
    String payload;
    try {
      payload = objectMapper.writeValueAsString(brief);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("Unable to serialize editorial strategy feedback", exception);
    }
    EditorialStrategyProfile profile =
        profiles.save(
            new EditorialStrategyProfile(
                brief.from(), brief.to(), brief.minimumSampleSize(), payload));
    return toResponse(profile);
  }

  @Transactional
  public ProfileResponse activate(Long profileId, String reviewer) {
    if (profileId == null || profileId <= 0) {
      throw new IllegalArgumentException("Positive profileId is required");
    }
    EditorialStrategyProfile selected =
        profiles
            .findByIdForUpdate(profileId)
            .orElseThrow(() -> new EditorialStrategyProfileNotFoundException(profileId));
    List<EditorialStrategyProfile> activeProfiles =
        profiles.findAllByStatus(EditorialStrategyProfileStatus.ACTIVE);
    for (EditorialStrategyProfile active : activeProfiles) {
      if (!active.getId().equals(profileId)) {
        active.archive();
      }
    }
    profiles.saveAll(activeProfiles);
    // Release the old active slot before activating the selected profile. The database unique
    // generated-column constraint remains the final guard against concurrent activations.
    profiles.flush();
    selected.activate(reviewer, Instant.now(clock));
    profiles.save(selected);
    return toResponse(selected);
  }

  @Transactional(readOnly = true)
  public Optional<ProfileResponse> findActive() {
    return profiles
        .findFirstByStatusOrderByIdDesc(EditorialStrategyProfileStatus.ACTIVE)
        .map(this::toResponse);
  }

  @Transactional(readOnly = true)
  public ProfileResponse getActive() {
    EditorialStrategyProfile profile =
        profiles
            .findFirstByStatusOrderByIdDesc(EditorialStrategyProfileStatus.ACTIVE)
            .orElseThrow(
                () ->
                    new EditorialStrategyProfileNotFoundException(
                        "No active editorial strategy profile"));
    return toResponse(profile);
  }

  @Transactional(readOnly = true)
  public ProfileResponse get(Long profileId) {
    if (profileId == null || profileId <= 0) {
      throw new IllegalArgumentException("Positive profileId is required");
    }
    EditorialStrategyProfile profile =
        profiles
            .findById(profileId)
            .orElseThrow(() -> new EditorialStrategyProfileNotFoundException(profileId));
    return toResponse(profile);
  }

  private ProfileResponse toResponse(EditorialStrategyProfile profile) {
    try {
      return new ProfileResponse(
          profile.getId(),
          profile.getStatus(),
          profile.getReportFrom(),
          profile.getReportTo(),
          profile.getMinimumSampleSize(),
          objectMapper.readTree(profile.getPayloadJson()),
          profile.getActivatedBy(),
          profile.getActivatedAt());
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("Stored editorial strategy profile is invalid", exception);
    }
  }

  public record ProfileResponse(
      Long profileVersion,
      EditorialStrategyProfileStatus status,
      Instant reportFrom,
      Instant reportTo,
      int minimumSampleSize,
      JsonNode strategyContext,
      String activatedBy,
      Instant activatedAt) {}
}
