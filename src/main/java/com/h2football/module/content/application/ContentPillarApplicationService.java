package com.h2football.module.content.application;

import com.h2football.module.analytics.application.MatchAnalyticsNotFoundException;
import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.analytics.domain.repository.MatchAnalyticsRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ContentPillarApplicationService {
  private final MatchAnalyticsRepository analytics;

  public ContentPillarApplicationService(MatchAnalyticsRepository analytics) {
    this.analytics = analytics;
  }

  public List<ContentPillar> findPillars(Long matchId, Provider provider) {
    if (matchId == null || matchId <= 0 || provider == null) {
      throw new IllegalArgumentException("Positive matchId and provider are required");
    }

    MatchAnalytics snapshot =
        analytics
            .findByMatchIdAndProvider(matchId, provider)
            .orElseThrow(() -> new MatchAnalyticsNotFoundException(matchId, provider));

    if (snapshot.getStatus() != MatchAnalyticsStatus.READY) {
      return List.of();
    }

    List<ContentPillar> pillars = new ArrayList<>();
    addExpectedGoalsPillar(snapshot, pillars);
    addFormComparisonPillar(snapshot, pillars);
    addOutcomeDistributionPillar(snapshot, pillars);
    addGoalsProfilePillar(snapshot, pillars);
    addMatchAttractivenessPillar(snapshot, pillars);

    return pillars.stream()
        .sorted(
            Comparator.comparingInt(ContentPillar::priorityScore)
                .reversed()
                .thenComparing(ContentPillar::pillarType))
        .toList();
  }

  private void addExpectedGoalsPillar(MatchAnalytics a, List<ContentPillar> out) {
    if (a.getHomeExpectedGoals() == null || a.getAwayExpectedGoals() == null) return;
    out.add(
        pillar(
            "EXPECTED_GOALS",
            "xG và chất lượng cơ hội",
            "Hai đội tạo ra chất lượng cơ hội dự kiến khác nhau như thế nào?",
            "INFOGRAPHIC",
            90,
            a,
            evidence("homeExpectedGoals", "xG đội chủ nhà", a.getHomeExpectedGoals()),
            evidence("awayExpectedGoals", "xG đội khách", a.getAwayExpectedGoals())));
  }

  private void addFormComparisonPillar(MatchAnalytics a, List<ContentPillar> out) {
    if (a.getHomeFormIndex() == null || a.getAwayFormIndex() == null) return;
    out.add(
        pillar(
            "FORM_COMPARISON",
            "So sánh phong độ gần đây",
            "Chỉ số phong độ EMA cho thấy hai đội đang ở trạng thái nào?",
            "CAROUSEL",
            82,
            a,
            evidence("homeFormIndex", "Phong độ EMA chủ nhà", a.getHomeFormIndex()),
            evidence("awayFormIndex", "Phong độ EMA đội khách", a.getAwayFormIndex()),
            evidence(
                "homeHistoryMatches",
                "Số trận lịch sử chủ nhà",
                BigDecimal.valueOf(a.getHomeHistoryMatches())),
            evidence(
                "awayHistoryMatches",
                "Số trận lịch sử đội khách",
                BigDecimal.valueOf(a.getAwayHistoryMatches()))));
  }

  private void addOutcomeDistributionPillar(MatchAnalytics a, List<ContentPillar> out) {
    if (a.getHomeWinProbability() == null
        || a.getDrawProbability() == null
        || a.getAwayWinProbability() == null) return;
    out.add(
        pillar(
            "OUTCOME_DISTRIBUTION",
            "Phân phối xác suất kết quả",
            "Mô hình phân bổ xác suất giữa ba khả năng kết quả ra sao?",
            "DATA_STORY",
            85,
            a,
            evidence("homeWinProbability", "Xác suất chủ nhà", a.getHomeWinProbability()),
            evidence("drawProbability", "Xác suất hòa", a.getDrawProbability()),
            evidence("awayWinProbability", "Xác suất đội khách", a.getAwayWinProbability())));
  }

  private void addGoalsProfilePillar(MatchAnalytics a, List<ContentPillar> out) {
    if (a.getBothTeamsScoreProbability() == null || a.getOver25Probability() == null) return;
    out.add(
        pillar(
            "GOALS_PROFILE",
            "Hồ sơ bàn thắng",
            "Các chỉ số mô hình mô tả xu hướng bàn thắng của trận đấu như thế nào?",
            "SHORT_VIDEO",
            78,
            a,
            evidence(
                "bothTeamsScoreProbability",
                "Xác suất hai đội cùng ghi bàn",
                a.getBothTeamsScoreProbability()),
            evidence("over25Probability", "Xác suất trên 2.5 bàn", a.getOver25Probability())));
  }

  private void addMatchAttractivenessPillar(MatchAnalytics a, List<ContentPillar> out) {
    if (a.getMatchAttractivenessIndex() == null) return;
    out.add(
        pillar(
            "MATCH_ATTRACTIVENESS",
            "Điểm nhấn đáng chú ý của trận đấu",
            "Những yếu tố thống kê nào góp phần tạo nên chỉ số hấp dẫn của trận đấu?",
            "EDITORIAL_POST",
            70,
            a,
            evidence(
                "matchAttractivenessIndex",
                "Chỉ số hấp dẫn trận đấu",
                a.getMatchAttractivenessIndex())));
  }

  private ContentPillar pillar(
      String type,
      String title,
      String question,
      String format,
      int baseScore,
      MatchAnalytics a,
      Evidence... evidence) {
    int completeness = (int) Math.min(10, evidence.length * 2);
    int score = Math.min(100, baseScore + completeness);
    var match = a.getMatch();
    return new ContentPillar(
        type,
        title,
        question,
        format,
        score,
        match.getId(),
        match.getSeason().getLeague().getName(),
        match.getHomeTeam().getName(),
        match.getAwayTeam().getName(),
        a.getProvider(),
        a.getModelVersion(),
        a.getComputedAt(),
        List.of(evidence));
  }

  private Evidence evidence(String field, String label, BigDecimal value) {
    return new Evidence(field, label, value.stripTrailingZeros().toPlainString());
  }

  public record Evidence(String sourceField, String label, String value) {}

  public record ContentPillar(
      String pillarType,
      String title,
      String editorialQuestion,
      String suggestedFormat,
      int priorityScore,
      Long matchId,
      String league,
      String homeTeam,
      String awayTeam,
      Provider provider,
      String modelVersion,
      java.time.Instant analyticsComputedAt,
      List<Evidence> evidence) {}
}
