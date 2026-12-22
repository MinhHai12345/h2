package com.h2football.module.content.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "content_draft_evidence")
public class ContentDraftEvidence extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "draft_id", nullable = false)
  private ContentDraft draft;

  @Column(name = "claim_key", nullable = false, length = 80)
  private String claimKey;

  @Column(name = "claim_label", nullable = false, length = 160)
  private String claimLabel;

  @Column(name = "source_type", nullable = false, length = 40)
  private String sourceType;

  @Column(name = "source_record_id", nullable = false)
  private Long sourceRecordId;

  @Column(name = "source_field", nullable = false, length = 80)
  private String sourceField;

  @Column(name = "source_value", nullable = false, length = 80)
  private String sourceValue;

  protected ContentDraftEvidence() {}

  ContentDraftEvidence(
      ContentDraft draft,
      String claimKey,
      String claimLabel,
      String sourceType,
      Long sourceRecordId,
      String sourceField,
      String sourceValue) {
    if (draft == null || sourceRecordId == null) {
      throw new IllegalArgumentException("Draft and sourceRecordId are required");
    }
    this.draft = draft;
    this.claimKey = required(claimKey, "claimKey", 80);
    this.claimLabel = required(claimLabel, "claimLabel", 160);
    this.sourceType = required(sourceType, "sourceType", 40);
    this.sourceRecordId = sourceRecordId;
    this.sourceField = required(sourceField, "sourceField", 80);
    this.sourceValue = required(sourceValue, "sourceValue", 80);
  }

  private static String required(String value, String field, int maxLength) {
    if (value == null || value.isBlank() || value.trim().length() > maxLength) {
      throw new IllegalArgumentException(field + " is invalid");
    }
    return value.trim();
  }

  public Long getId() {
    return id;
  }

  public String getClaimKey() {
    return claimKey;
  }

  public String getClaimLabel() {
    return claimLabel;
  }

  public String getSourceType() {
    return sourceType;
  }

  public Long getSourceRecordId() {
    return sourceRecordId;
  }

  public String getSourceField() {
    return sourceField;
  }

  public String getSourceValue() {
    return sourceValue;
  }
}
