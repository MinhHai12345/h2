package com.h2football.module.content.application;

import com.h2football.module.analytics.application.MatchAnalyticsNotFoundException;
import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.analytics.domain.repository.MatchAnalyticsRepository;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import com.h2football.module.content.domain.repository.ContentDraftRepository;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.publication.application.EditorialStrategyProfileService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ContentDraftApplicationService {
  private static final Logger log = LoggerFactory.getLogger(ContentDraftApplicationService.class);
  private static final Pattern NUMERIC_TOKEN = Pattern.compile("(?<![\\p{L}])\\d+(?:[.,]\\d+)?%?");
  public static final String TEMPLATE_VERSION = "match-preview-vi-v1";
  private static final DateTimeFormatter KICKOFF_FORMAT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm 'UTC'").withZone(java.time.ZoneOffset.UTC);

  private final MatchAnalyticsRepository analytics;
  private final ContentDraftRepository drafts;
  private final Clock clock;
  private final EditorialStrategyProfileService strategyProfiles;
  private final ContentDraftQualityService quality = new ContentDraftQualityService();
  private final List<ContentGenerationProvider> generationProviders;
  private final ContentGenerationService contentGenerationService;

  public ContentDraftApplicationService(
      MatchAnalyticsRepository analytics, ContentDraftRepository drafts) {
    this(analytics, drafts, Clock.systemUTC(), null, List.of());
  }

  ContentDraftApplicationService(
      MatchAnalyticsRepository analytics, ContentDraftRepository drafts, Clock clock) {
    this(analytics, drafts, clock, null, List.of());
  }

  public ContentDraftApplicationService(
      MatchAnalyticsRepository analytics,
      ContentDraftRepository drafts,
      Clock clock,
      EditorialStrategyProfileService strategyProfiles) {
    this(analytics, drafts, clock, strategyProfiles, List.of(), null);
  }

  public ContentDraftApplicationService(
      MatchAnalyticsRepository analytics,
      ContentDraftRepository drafts,
      Clock clock,
      EditorialStrategyProfileService strategyProfiles,
      List<ContentGenerationProvider> generationProviders) {
    this(analytics, drafts, clock, strategyProfiles, generationProviders, null);
  }

  @Autowired
  public ContentDraftApplicationService(
      MatchAnalyticsRepository analytics,
      ContentDraftRepository drafts,
      Clock clock,
      EditorialStrategyProfileService strategyProfiles,
      List<ContentGenerationProvider> generationProviders,
      ContentGenerationService contentGenerationService) {
    this.analytics = analytics;
    this.drafts = drafts;
    this.clock = clock;
    this.strategyProfiles = strategyProfiles;
    this.generationProviders =
        generationProviders == null ? List.of() : List.copyOf(generationProviders);
    this.contentGenerationService = contentGenerationService;
  }

  public ContentDraft generate(Long matchId, Provider provider) {
    if (matchId == null || matchId <= 0 || provider == null) {
      throw new IllegalArgumentException("Positive matchId and provider are required");
    }
    MatchAnalytics snapshot =
        analytics
            .findByMatchIdAndProviderForUpdate(matchId, provider)
            .orElseThrow(() -> new MatchAnalyticsNotFoundException(matchId, provider));

    Optional<EditorialStrategyProfileService.ProfileResponse> activeProfile =
        strategyProfiles == null ? Optional.empty() : strategyProfiles.findActive();
    var existing =
        drafts.findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
            matchId, provider, snapshot.getModelVersion(), TEMPLATE_VERSION);
    if (existing.isPresent()) {
      ContentDraft latest = existing.get();
      Long activeProfileVersion =
          activeProfile
              .map(EditorialStrategyProfileService.ProfileResponse::profileVersion)
              .orElse(null);
      if (snapshot.getComputedAt().equals(latest.getAnalyticsComputedAt())
          && Objects.equals(activeProfileVersion, latest.getStrategyProfileVersion())) {
        return latest;
      }
      return createDraft(snapshot, latest.getRevision() + 1, activeProfile);
    }
    return createDraft(snapshot, 1, activeProfile);
  }

  public ContentDraft get(Long draftId) {
    if (draftId == null || draftId <= 0) {
      throw new IllegalArgumentException("Positive draftId is required");
    }
    return drafts.findById(draftId).orElseThrow(() -> new ContentDraftNotFoundException(draftId));
  }

  @Transactional(readOnly = true)
  public List<ContentDraft> findByMatch(Long matchId) {
    if (matchId == null || matchId <= 0) {
      throw new IllegalArgumentException("Positive matchId is required");
    }
    return drafts.findAllByMatchIdOrderByCreatedAtDesc(matchId);
  }

  @Transactional(readOnly = true)
  public List<ContentDraft> findReviewQueue(int limit) {
    if (limit < 1 || limit > 100) {
      throw new IllegalArgumentException("limit must be between 1 and 100");
    }
    return drafts
        .findAllByStatusOrderByCreatedAtAsc(
            ContentDraftStatus.NEEDS_REVIEW, PageRequest.of(0, limit))
        .getContent();
  }

  public ContentDraft submitForReview(Long draftId) {
    ContentDraft draft = get(draftId);
    draft.submitForReview();
    return drafts.save(draft);
  }

  public ContentDraft approve(Long draftId, String reviewer, String note) {
    ContentDraft draft = get(draftId);
    ContentDraftQualityService.QualityReport report = quality.evaluate(draft);
    if (!report.passed()) {
      throw new IllegalStateException(
          "Content quality validation failed: " + String.join(",", report.blockers()));
    }
    draft.approve(reviewer, Instant.now(clock), note);
    return drafts.save(draft);
  }

  public ContentDraft reject(Long draftId, String reviewer, String reason) {
    ContentDraft draft = get(draftId);
    draft.reject(reviewer, Instant.now(clock), reason);
    return drafts.save(draft);
  }

  private ContentDraft createDraft(
      MatchAnalytics snapshot,
      int revision,
      Optional<EditorialStrategyProfileService.ProfileResponse> activeProfile) {
    var match = snapshot.getMatch();
    String home = match.getHomeTeam().getName();
    String away = match.getAwayTeam().getName();
    String league = match.getSeason().getLeague().getName();
    ContentDraftStatus status =
        snapshot.getStatus() == MatchAnalyticsStatus.READY
            ? ContentDraftStatus.GENERATED
            : ContentDraftStatus.BLOCKED_INSUFFICIENT_DATA;
    String title = home + " vs " + away + " | Nhận định trước trận";
    if (title.length() > 200) {
      title = title.substring(0, 200);
    }
    String body =
        status == ContentDraftStatus.GENERATED
            ? buildReadyBody(snapshot, league, home, away)
            : buildInsufficientBody(snapshot, league, home, away);
    ContentDraft draft =
        new ContentDraft(
            match,
            snapshot,
            snapshot.getProvider(),
            status,
            title,
            body,
            snapshot.getModelVersion(),
            TEMPLATE_VERSION,
            revision);
    if (activeProfile.isPresent()) {
      var profile = activeProfile.get();
      draft.attachStrategyProfile(profile.profileVersion(), resolveStrategyGuidance(profile));
    }
    if (status == ContentDraftStatus.GENERATED) {
      addEvidence(draft, snapshot);
      draft = drafts.save(draft);
      generateEditorialCopy(draft, snapshot, title, body);
    }
    return drafts.save(draft);
  }

  private String buildReadyBody(MatchAnalytics snapshot, String league, String home, String away) {
    return "📊 PHÂN TÍCH TRƯỚC TRẬN\n\n"
        + league
        + "\n"
        + home
        + " vs "
        + away
        + "\nThời gian: "
        + KICKOFF_FORMAT.format(snapshot.getMatch().getKickoffAt())
        + "\n\n🔎 CHỈ SỐ MÔ HÌNH\n"
        + "xG dự kiến: "
        + number(snapshot.getHomeExpectedGoals())
        + " - "
        + number(snapshot.getAwayExpectedGoals())
        + "\n"
        + "Xác suất kết quả: Chủ nhà "
        + percent(snapshot.getHomeWinProbability())
        + " | Hòa "
        + percent(snapshot.getDrawProbability())
        + " | Đội khách "
        + percent(snapshot.getAwayWinProbability())
        + "\n"
        + "Khả năng hai đội cùng ghi bàn: "
        + percent(snapshot.getBothTeamsScoreProbability())
        + "\n"
        + "Chỉ số hấp dẫn trận đấu (MAI): "
        + number(snapshot.getMatchAttractivenessIndex())
        + "/100\n"
        + "Phong độ EMA: "
        + home
        + " "
        + number(snapshot.getHomeFormIndex())
        + " | "
        + away
        + " "
        + number(snapshot.getAwayFormIndex())
        + "\n"
        + "Số trận lịch sử: "
        + snapshot.getHomeHistoryMatches()
        + " / "
        + snapshot.getAwayHistoryMatches()
        + "\n\nNguồn dữ liệu: "
        + snapshot.getProvider()
        + " | Model: "
        + snapshot.getModelVersion()
        + "\nTính toán lúc: "
        + KICKOFF_FORMAT.format(snapshot.getComputedAt())
        + "\n\nLưu ý: Các xác suất là kết quả mô hình thống kê, không phải kết quả chắc chắn.";
  }

  private String resolveStrategyGuidance(EditorialStrategyProfileService.ProfileResponse profile) {
    if (profile.strategyContext() == null
        || !profile.strategyContext().path("sufficientEvidence").asBoolean(false)) {
      return null;
    }
    var pillars = profile.strategyContext().path("pillars");
    if (!pillars.isArray()) {
      return null;
    }
    StringBuilder guidance = new StringBuilder();
    int added = 0;
    for (var pillar : pillars) {
      if (pillar.path("sampleSizeQualified").asBoolean(false) && added < 3) {
        if (added > 0) {
          guidance.append("\n");
        }
        guidance
            .append(pillar.path("pillarType").asText("CONTENT"))
            .append(": ")
            .append(pillar.path("suggestedNextAction").asText());
        added++;
      }
    }
    return added == 0 ? null : guidance.toString();
  }

  private String buildInsufficientBody(
      MatchAnalytics snapshot, String league, String home, String away) {
    return "📊 PHÂN TÍCH TRƯỚC TRẬN\n\n"
        + league
        + "\n"
        + home
        + " vs "
        + away
        + "\nThời gian: "
        + KICKOFF_FORMAT.format(snapshot.getMatch().getKickoffAt())
        + "\n\nChưa đủ dữ liệu lịch sử để tính toán bộ chỉ số trước trận. "
        + "Bản nháp đang được giữ lại và không đưa ra xác suất hoặc xG ước lượng.\nLý do: "
        + (snapshot.getInsufficientDataReason() == null
            ? "Chưa có đủ quan sát dữ liệu."
            : snapshot.getInsufficientDataReason())
        + "\nNguồn dữ liệu: "
        + snapshot.getProvider()
        + " | Model: "
        + snapshot.getModelVersion();
  }

  private void generateEditorialCopy(
      ContentDraft draft, MatchAnalytics snapshot, String baselineTitle, String baselineBody) {
    List<ContentGenerationProvider.EvidenceItem> evidence =
        draft.getEvidence().stream()
            .map(
                item ->
                    new ContentGenerationProvider.EvidenceItem(
                        item.getClaimKey(),
                        item.getClaimLabel(),
                        quality.renderEvidenceValue(item),
                        item.getSourceField()))
            .toList();
    String matchContext =
        snapshot.getMatch().getHomeTeam().getName()
            + " vs "
            + snapshot.getMatch().getAwayTeam().getName()
            + " | "
            + snapshot.getMatch().getSeason().getLeague().getName()
            + " | "
            + KICKOFF_FORMAT.format(snapshot.getMatch().getKickoffAt());
    ContentGenerationProvider.GenerationRequest request =
        new ContentGenerationProvider.GenerationRequest(
            "vi", "MATCH_PREVIEW", matchContext, baselineTitle, baselineBody, evidence);
    if (contentGenerationService != null) {
      contentGenerationService.generate(draft, request, baselineTitle, baselineBody);
      return;
    }
    if (generationProviders.isEmpty()) return;
    try {
      ContentGenerationProvider.GeneratedContent generated =
          generationProviders.get(0).generate(request);
      if (!containsOnlyBaselineNumbers(generated.title(), baselineTitle)
          || !containsOnlyBaselineNumbers(generated.body(), baselineBody)) return;
      draft.replaceGeneratedContent(generated.title(), generated.body());
      ContentDraftQualityService.QualityReport report = quality.evaluate(draft);
      if (!report.passed()) draft.replaceGeneratedContent(baselineTitle, baselineBody);
    } catch (RuntimeException exception) {
      draft.replaceGeneratedContent(baselineTitle, baselineBody);
      log.warn(
          "LLM generation failed for matchId={}; deterministic content retained: {}",
          snapshot.getMatch().getId(),
          exception.getClass().getSimpleName());
    }
  }

  private boolean containsOnlyBaselineNumbers(String generatedBody, String baselineBody) {
    Set<String> allowed = numericTokens(baselineBody);
    return numericTokens(generatedBody).stream().allMatch(allowed::contains);
  }

  private Set<String> numericTokens(String value) {
    Set<String> tokens = new java.util.HashSet<>();
    Matcher matcher = NUMERIC_TOKEN.matcher(value);
    while (matcher.find()) tokens.add(matcher.group());
    return tokens;
  }

  private void addEvidence(ContentDraft draft, MatchAnalytics snapshot) {
    List<EvidenceValue> values =
        List.of(
            new EvidenceValue(
                "home_xg", "xG đội chủ nhà", "homeExpectedGoals", snapshot.getHomeExpectedGoals()),
            new EvidenceValue(
                "away_xg", "xG đội khách", "awayExpectedGoals", snapshot.getAwayExpectedGoals()),
            new EvidenceValue(
                "home_win_probability",
                "Xác suất chủ nhà",
                "homeWinProbability",
                snapshot.getHomeWinProbability()),
            new EvidenceValue(
                "draw_probability",
                "Xác suất hòa",
                "drawProbability",
                snapshot.getDrawProbability()),
            new EvidenceValue(
                "away_win_probability",
                "Xác suất đội khách",
                "awayWinProbability",
                snapshot.getAwayWinProbability()),
            new EvidenceValue(
                "both_teams_score_probability",
                "Xác suất hai đội cùng ghi bàn",
                "bothTeamsScoreProbability",
                snapshot.getBothTeamsScoreProbability()),
            new EvidenceValue(
                "match_attractiveness_index",
                "Chỉ số hấp dẫn trận đấu",
                "matchAttractivenessIndex",
                snapshot.getMatchAttractivenessIndex()),
            new EvidenceValue(
                "home_form_index",
                "Phong độ EMA chủ nhà",
                "homeFormIndex",
                snapshot.getHomeFormIndex()),
            new EvidenceValue(
                "away_form_index",
                "Phong độ EMA đội khách",
                "awayFormIndex",
                snapshot.getAwayFormIndex()),
            new EvidenceValue(
                "home_history_matches",
                "Số trận lịch sử chủ nhà",
                "homeHistoryMatches",
                BigDecimal.valueOf(snapshot.getHomeHistoryMatches())),
            new EvidenceValue(
                "away_history_matches",
                "Số trận lịch sử đội khách",
                "awayHistoryMatches",
                BigDecimal.valueOf(snapshot.getAwayHistoryMatches())));
    for (EvidenceValue value : values) {
      if (value.value() != null) {
        draft.addEvidence(
            value.key(),
            value.label(),
            "MATCH_ANALYTICS",
            snapshot.getId(),
            value.field(),
            value.value().stripTrailingZeros().toPlainString());
      }
    }
  }

  private String number(BigDecimal value) {
    return value == null
        ? "Chưa có dữ liệu"
        : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
  }

  private String percent(BigDecimal value) {
    return value == null
        ? "Chưa có dữ liệu"
        : value.multiply(BigDecimal.valueOf(100)).setScale(1, RoundingMode.HALF_UP).toPlainString()
            + "%";
  }

  private record EvidenceValue(String key, String label, String field, BigDecimal value) {}
}
