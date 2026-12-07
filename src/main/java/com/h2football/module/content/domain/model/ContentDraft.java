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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(
    name = "content_drafts",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_content_draft_generation",
            columnNames = {"match_id", "provider", "model_version", "template_version"}))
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
    if (match == null || analytics == null || provider == null || status == null) {
      throw new IllegalArgumentException("Match, analytics, provider and status are required");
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

  private static String required(String value, String field, int maxLength) {
    if (value == null || value.isBlank() || value.trim().length() > maxLength) {
      throw new IllegalArgumentException(field + " is invalid");
    }
    return value.trim();
  }

  public Long getId() { return id; }
  public Match getMatch() { return match; }
  public MatchAnalytics getAnalytics() { return analytics; }
  public Provider getProvider() { return provider; }
  public ContentDraftStatus getStatus() { return status; }
  public String getTitle() { return title; }
  public String getBody() { return body; }
  public String getModelVersion() { return modelVersion; }
  public String getTemplateVersion() { return templateVersion; }
  public List<ContentDraftEvidence> getEvidence() {
    return Collections.unmodifiableList(evidence);
  }
}
