package com.h2football.module.content.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.match.domain.model.Match;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(
    name = "content_drafts",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_content_draft_revision",
            columnNames = {
              "match_id",
              "provider",
              "model_version",
              "template_version",
              "revision"
            }))
public class ContentDraft extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "match_id", nullable = false)
  private Match match;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "analytics_id", nullable = false)
  private MatchAnalytics analytics;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private Provider provider;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private ContentDraftStatus status;

  @Column(nullable = false, length = 200)
  private String title;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String body;

  @Column(name = "model_version", nullable = false, length = 40)
  private String modelVersion;

  @Column(name = "template_version", nullable = false, length = 40)
  private String templateVersion;

  @Column(nullable = false)
  private int revision;

  @Column(name = "analytics_computed_at")
  private Instant analyticsComputedAt;

  @Column(name = "strategy_profile_version")
  private Long strategyProfileVersion;

  @Column(name = "strategy_guidance", columnDefinition = "TEXT")
  private String strategyGuidance;

  @Column(name = "reviewed_by", length = 120)
  private String reviewedBy;

  @Column(name = "reviewed_at")
  private Instant reviewedAt;

  @Column(name = "review_note", length = 1000)
  private String reviewNote;

  @OneToMany(mappedBy = "draft", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<ContentDraftEvidence> evidence = new ArrayList<>();

  protected ContentDraft() {}

  public ContentDraft(
      Match match,
      MatchAnalytics analytics,
      Provider provider,
      ContentDraftStatus status,
      String title,
      String body,
      String modelVersion,
      String templateVersion) {
    this(match, analytics, provider, status, title, body, modelVersion, templateVersion, 1);
  }

  public ContentDraft(
      Match match,
      MatchAnalytics analytics,
      Provider provider,
      ContentDraftStatus status,
      String title,
      String body,
      String modelVersion,
      String templateVersion,
      int revision) {
    if (match == null || analytics == null || provider == null || status == null) {
      throw new IllegalArgumentException("Match, analytics, provider and status are required");
    }
    if (analytics.getComputedAt() == null) {
      throw new IllegalArgumentException("Analytics computedAt is required");
    }
    if (revision <= 0) {
      throw new IllegalArgumentException("revision must be positive");
    }
    this.match = match;
    this.analytics = analytics;
    this.provider = provider;
    this.status = status;
    this.title = required(title, "title", 200);
    if (body == null || body.isBlank()) {
      throw new IllegalArgumentException("body is required");
    }
    this.body = body.trim();
    this.modelVersion = required(modelVersion, "modelVersion", 40);
    this.templateVersion = required(templateVersion, "templateVersion", 40);
    this.revision = revision;
    this.analyticsComputedAt = analytics.getComputedAt();
  }

  public void attachStrategyProfile(Long profileVersion, String guidance) {
    if (profileVersion == null) {
      return;
    }
    if (profileVersion <= 0) {
      throw new IllegalArgumentException("strategyProfileVersion must be positive");
    }
    if (strategyProfileVersion != null && !strategyProfileVersion.equals(profileVersion)) {
      throw new IllegalStateException("Strategy profile version is immutable once attached");
    }
    strategyProfileVersion = profileVersion;
    strategyGuidance = guidance == null || guidance.isBlank() ? null : guidance.trim();
  }

  public void addEvidence(
      String claimKey,
      String claimLabel,
      String sourceType,
      Long sourceRecordId,
      String sourceField,
      String sourceValue) {
    evidence.add(
        new ContentDraftEvidence(
            this, claimKey, claimLabel, sourceType, sourceRecordId, sourceField, sourceValue));
  }

  public void replaceGeneratedContent(String title, String body) {
    if (status != ContentDraftStatus.GENERATED) {
      throw new IllegalStateException(
          "Only generated drafts can be revised by the content generator");
    }
    this.title = required(title, "title", 200);
    if (body == null || body.isBlank()) {
      throw new IllegalArgumentException("body is required");
    }
    this.body = body.trim();
  }

  public void submitForReview() {
    if (status != ContentDraftStatus.GENERATED) {
      throw new IllegalStateException("Only generated drafts can be submitted for review");
    }
    status = ContentDraftStatus.NEEDS_REVIEW;
  }

  public void approve(String reviewer, Instant reviewedAt, String note) {
    requireReviewState();
    String normalizedReviewer = required(reviewer, "reviewer", 120);
    if (reviewedAt == null) {
      throw new IllegalArgumentException("reviewedAt is required");
    }
    String normalizedNote = optional(note, 1000);
    this.reviewedBy = normalizedReviewer;
    this.reviewedAt = reviewedAt;
    this.reviewNote = normalizedNote;
    this.status = ContentDraftStatus.APPROVED;
  }

  public void reject(String reviewer, Instant reviewedAt, String reason) {
    requireReviewState();
    String normalizedReviewer = required(reviewer, "reviewer", 120);
    if (reviewedAt == null) {
      throw new IllegalArgumentException("reviewedAt is required");
    }
    String normalizedReason = required(reason, "reason", 1000);
    this.reviewedBy = normalizedReviewer;
    this.reviewedAt = reviewedAt;
    this.reviewNote = normalizedReason;
    this.status = ContentDraftStatus.REJECTED;
  }

  private void requireReviewState() {
    if (status != ContentDraftStatus.NEEDS_REVIEW) {
      throw new IllegalStateException("Draft must be in NEEDS_REVIEW state");
    }
  }

  private static String required(String value, String field, int maxLength) {
    if (value == null || value.isBlank() || value.trim().length() > maxLength) {
      throw new IllegalArgumentException(field + " is invalid");
    }
    return value.trim();
  }

  private static String optional(String value, int maxLength) {
    if (value == null || value.isBlank()) {
      return null;
    }
    if (value.trim().length() > maxLength) {
      throw new IllegalArgumentException("review note is too long");
    }
    return value.trim();
  }

  public Long getId() {
    return id;
  }

  public Match getMatch() {
    return match;
  }

  public MatchAnalytics getAnalytics() {
    return analytics;
  }

  public Provider getProvider() {
    return provider;
  }

  public ContentDraftStatus getStatus() {
    return status;
  }

  public String getTitle() {
    return title;
  }

  public String getBody() {
    return body;
  }

  public String getModelVersion() {
    return modelVersion;
  }

  public String getTemplateVersion() {
    return templateVersion;
  }

  public int getRevision() {
    return revision;
  }

  public Instant getAnalyticsComputedAt() {
    return analyticsComputedAt;
  }

  public Long getStrategyProfileVersion() {
    return strategyProfileVersion;
  }

  public String getStrategyGuidance() {
    return strategyGuidance;
  }

  public String getReviewedBy() {
    return reviewedBy;
  }

  public Instant getReviewedAt() {
    return reviewedAt;
  }

  public String getReviewNote() {
    return reviewNote;
  }

  public List<ContentDraftEvidence> getEvidence() {
    return Collections.unmodifiableList(evidence);
  }
}
