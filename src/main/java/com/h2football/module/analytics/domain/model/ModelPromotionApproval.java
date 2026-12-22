package com.h2football.module.analytics.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "model_promotion_approvals", indexes = @Index(name = "idx_model_promotion_approval_provider_status", columnList = "provider, status"))
public class ModelPromotionApproval extends AuditableEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  @Enumerated(EnumType.STRING) @Column(nullable=false, length=40, updatable=false) private Provider provider;
  @Column(name="model_version", nullable=false, length=40, updatable=false) private String modelVersion;
  @Column(name="season_id", nullable=false, updatable=false) private Long seasonId;
  @Column(name="minimum_sample_size", nullable=false, updatable=false) private int minimumSampleSize;
  @Column(nullable=false, length=100, updatable=false) private String requestedBy;
  @Column(nullable=false, length=1000, updatable=false) private String reason;
  @Enumerated(EnumType.STRING) @Column(nullable=false, length=20) private ModelPromotionApprovalStatus status;
  @Column(name="reviewed_by", length=100) private String reviewedBy;
  @Column(name="review_reason", length=1000) private String reviewReason;
  @Column(name="requested_at", nullable=false, updatable=false) private Instant requestedAt;
  @Column(name="reviewed_at") private Instant reviewedAt;
  protected ModelPromotionApproval() {}
  public ModelPromotionApproval(Provider provider, String modelVersion, Long seasonId, int minimumSampleSize, String requester, String reason, Instant now) {
    if (provider==null || modelVersion==null || modelVersion.isBlank() || modelVersion.trim().length()>40 || seasonId==null || seasonId<=0 || minimumSampleSize<2 || requester==null || requester.isBlank() || requester.trim().length()>100 || reason==null || reason.isBlank() || reason.trim().length()>1000 || now==null) throw new IllegalArgumentException("Invalid promotion approval request");
    this.provider=provider; this.modelVersion=modelVersion.trim(); this.seasonId=seasonId; this.minimumSampleSize=minimumSampleSize; this.requestedBy=requester.trim(); this.reason=reason.trim(); this.requestedAt=now; this.status=ModelPromotionApprovalStatus.REQUESTED;
  }
  public void approve(String reviewer, String reviewReason, Instant now) { review(reviewer, reviewReason, now, ModelPromotionApprovalStatus.APPROVED); }
  public void reject(String reviewer, String reviewReason, Instant now) { review(reviewer, reviewReason, now, ModelPromotionApprovalStatus.REJECTED); }
  public void complete(Instant now) { if(status!=ModelPromotionApprovalStatus.APPROVED || now==null) throw new IllegalStateException("Only an approved request can be completed"); status=ModelPromotionApprovalStatus.COMPLETED; }
  private void review(String reviewer,String reviewReason,Instant now,ModelPromotionApprovalStatus next) {
    if(status!=ModelPromotionApprovalStatus.REQUESTED) throw new IllegalStateException("Only a requested promotion can be reviewed");
    if(reviewer==null || reviewer.isBlank() || reviewer.trim().length()>100 || reviewReason==null || reviewReason.isBlank() || reviewReason.trim().length()>1000 || now==null) throw new IllegalArgumentException("Reviewer, review reason and timestamp are required");
    if(requestedBy.equalsIgnoreCase(reviewer.trim())) throw new IllegalArgumentException("Promotion requester cannot review their own request");
    reviewedBy=reviewer.trim(); this.reviewReason=reviewReason.trim(); reviewedAt=now; status=next;
  }
  public Long getId(){return id;} public Provider getProvider(){return provider;} public String getModelVersion(){return modelVersion;}
  public Long getSeasonId(){return seasonId;} public int getMinimumSampleSize(){return minimumSampleSize;} public String getRequestedBy(){return requestedBy;}
  public String getReason(){return reason;} public ModelPromotionApprovalStatus getStatus(){return status;} public String getReviewedBy(){return reviewedBy;}
  public String getReviewReason(){return reviewReason;} public Instant getRequestedAt(){return requestedAt;} public Instant getReviewedAt(){return reviewedAt;}
}
