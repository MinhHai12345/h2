package com.h2football.module.content.application;

import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftEvidence;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ContentFormatApplicationService {
  private static final String EDITORIAL_CLOSING =
      "Theo dõi các phân tích tiếp theo để cập nhật dữ liệu trước trận.";
  private final ContentDraftApplicationService drafts;
  private final ContentDraftQualityService quality;

  public ContentFormatApplicationService(
      ContentDraftApplicationService drafts, ContentDraftQualityService quality) {
    this.drafts = drafts;
    this.quality = quality;
  }

  public List<ContentFormatVariant> generate(Long draftId) {
    ContentDraft draft = drafts.get(draftId);
    if (draft.getStatus() == ContentDraftStatus.BLOCKED_INSUFFICIENT_DATA
        || draft.getStatus() == ContentDraftStatus.REJECTED) {
      throw new IllegalStateException("Draft is not eligible for content formatting");
    }

    ContentDraftQualityService.QualityReport report = quality.evaluate(draft);
    if (!report.passed()) {
      throw new IllegalStateException(
          "Content quality validation failed: " + String.join(",", report.blockers()));
    }

    String title = draft.getTitle();
    String source = draft.getBody();
    List<String> evidence =
        draft.getEvidence().stream().map(ContentDraftEvidence::getClaimLabel).distinct().toList();

    return List.of(
        facebook(title, source, evidence),
        telegram(title, source, evidence),
        shortVideo(title, source, evidence),
        instagram(title, source),
        infographic(title, source, draft.getEvidence()));
  }

  private ContentFormatVariant facebook(String title, String source, List<String> evidence) {
    String body =
        title
            + "\n\n"
            + source
            + "\n\n"
            + "Các chỉ số được trích từ mô hình thống kê và snapshot dữ liệu đã lưu. "
            + "Đây là phân tích tham khảo, không phải kết quả chắc chắn.\n\n"
            + "Bạn chú ý nhất đến chỉ số nào trong trận đấu này?";
    return variant(ContentFormat.FACEBOOK_POST, title, body, List.of(body), evidence);
  }

  private ContentFormatVariant telegram(String title, String source, List<String> evidence) {
    String body = "📊 " + title + "\n\n" + source + "\n\n" + EDITORIAL_CLOSING;
    return variant(ContentFormat.TELEGRAM_BRIEF, title, body, List.of(body), evidence);
  }

  private ContentFormatVariant shortVideo(String title, String source, List<String> evidence) {
    List<String> segments =
        List.of(
            "HOOK (0–3s)\n" + title,
            "DỮ LIỆU (3–20s)\n" + source,
            "KẾT (20–30s)\n" + EDITORIAL_CLOSING);
    return variant(
        ContentFormat.SHORT_VIDEO_SCRIPT, title, String.join("\n\n", segments), segments, evidence);
  }

  private ContentFormatVariant instagram(String title, String source) {
    List<String> slides = new ArrayList<>();
    slides.add("SLIDE 1 — " + title);
    Arrays.stream(source.split("\\R\\s*\\R"))
        .map(String::trim)
        .filter(value -> !value.isBlank())
        .forEach(value -> slides.add(value));
    slides.add("SLIDE " + (slides.size() + 1) + " — " + EDITORIAL_CLOSING);
    return variant(
        ContentFormat.INSTAGRAM_CAROUSEL, title, String.join("\n\n", slides), slides, List.of());
  }

  private ContentFormatVariant infographic(
      String title, String source, List<ContentDraftEvidence> evidence) {
    List<String> blocks = new ArrayList<>();
    blocks.add(title);
    evidence.forEach(item -> blocks.add(item.getClaimLabel() + ": " + item.getSourceValue()));
    blocks.add("Nguồn: Match Analytics | " + EDITORIAL_CLOSING);
    return variant(
        ContentFormat.INFOGRAPHIC_BRIEF,
        title,
        String.join("\n", blocks),
        blocks,
        evidence.stream().map(ContentDraftEvidence::getClaimLabel).distinct().toList());
  }

  private ContentFormatVariant variant(
      ContentFormat format,
      String title,
      String body,
      List<String> segments,
      List<String> evidenceLabels) {
    return new ContentFormatVariant(format, title, body, segments, body.length(), evidenceLabels);
  }

  public enum ContentFormat {
    FACEBOOK_POST,
    TELEGRAM_BRIEF,
    SHORT_VIDEO_SCRIPT,
    INSTAGRAM_CAROUSEL,
    INFOGRAPHIC_BRIEF
  }

  public record ContentFormatVariant(
      ContentFormat format,
      String title,
      String body,
      List<String> segments,
      int characterCount,
      List<String> evidenceLabels) {}
}
