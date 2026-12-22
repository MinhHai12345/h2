package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.h2football.module.publication.domain.model.EditorialStrategyProfile;
import com.h2football.module.publication.domain.model.EditorialStrategyProfileStatus;
import com.h2football.module.publication.domain.repository.EditorialStrategyProfileRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class EditorialStrategyProfileServiceTest {
  private final ContentPerformanceFeedbackService feedback =
      mock(ContentPerformanceFeedbackService.class);
  private final EditorialStrategyProfileRepository profiles =
      mock(EditorialStrategyProfileRepository.class);
  private final Clock clock = Clock.fixed(Instant.parse("2026-12-08T00:00:00Z"), ZoneOffset.UTC);
  private final EditorialStrategyProfileService service =
      new EditorialStrategyProfileService(
          feedback, profiles, new ObjectMapper().findAndRegisterModules(), clock);

  @Test
  void createsDraftProfileFromPerformanceFeedback() {
    Instant from = Instant.parse("2026-12-01T00:00:00Z");
    Instant to = Instant.parse("2026-12-08T00:00:00Z");
    when(feedback.generate(from, to))
        .thenReturn(
            new ContentPerformanceFeedbackService.FeedbackBrief(
                from,
                to,
                5,
                true,
                "Review qualified signals",
                List.of(),
                List.of(),
                "Observational data only"));
    when(profiles.save(any(EditorialStrategyProfile.class)))
        .thenAnswer(
            invocation -> {
              EditorialStrategyProfile profile = invocation.getArgument(0);
              ReflectionTestUtils.setField(profile, "id", 42L);
              return profile;
            });

    var result = service.create(from, to);

    assertThat(result.profileVersion()).isEqualTo(42L);
    assertThat(result.status()).isEqualTo(EditorialStrategyProfileStatus.DRAFT);
    assertThat(result.strategyContext().path("sufficientEvidence").asBoolean()).isTrue();
    verify(profiles).save(any(EditorialStrategyProfile.class));
  }

  @Test
  void activatesSelectedDraftAndArchivesPreviouslyActiveProfile() {
    EditorialStrategyProfile previous =
        new EditorialStrategyProfile(
            Instant.parse("2026-11-01T00:00:00Z"),
            Instant.parse("2026-11-30T00:00:00Z"),
            5,
            "{\"sufficientEvidence\":true}");
    EditorialStrategyProfile selected =
        new EditorialStrategyProfile(
            Instant.parse("2026-12-01T00:00:00Z"),
            Instant.parse("2026-12-08T00:00:00Z"),
            5,
            "{\"sufficientEvidence\":true}");
    ReflectionTestUtils.setField(previous, "id", 1L);
    ReflectionTestUtils.setField(previous, "status", EditorialStrategyProfileStatus.ACTIVE);
    ReflectionTestUtils.setField(selected, "id", 2L);
    when(profiles.findByIdForUpdate(2L)).thenReturn(Optional.of(selected));
    when(profiles.findAllByStatus(EditorialStrategyProfileStatus.ACTIVE))
        .thenReturn(List.of(previous));
    when(profiles.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
    when(profiles.save(any(EditorialStrategyProfile.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    var result = service.activate(2L, "editor");

    assertThat(previous.getStatus()).isEqualTo(EditorialStrategyProfileStatus.ARCHIVED);
    assertThat(selected.getStatus()).isEqualTo(EditorialStrategyProfileStatus.ACTIVE);
    assertThat(result.activatedBy()).isEqualTo("editor");
    assertThat(result.activatedAt()).isEqualTo(clock.instant());
    verify(profiles).saveAll(List.of(previous));
  }
}
