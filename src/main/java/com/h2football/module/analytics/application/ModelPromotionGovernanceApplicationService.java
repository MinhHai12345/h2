package com.h2football.module.analytics.application;
import com.h2football.module.analytics.domain.model.ModelPromotionApproval;
import com.h2football.module.analytics.domain.model.ModelPromotionApprovalStatus;
import com.h2football.module.analytics.domain.repository.ModelPromotionApprovalRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
@Transactional
public class ModelPromotionGovernanceApplicationService {
  private final ModelPromotionApprovalRepository approvals;
  private final ModelRegistryApplicationService registry;
  private final Clock clock;
  public ModelPromotionGovernanceApplicationService(ModelPromotionApprovalRepository approvals, ModelRegistryApplicationService registry, Clock clock) { this.approvals=approvals; this.registry=registry; this.clock=clock; }
  @Transactional(readOnly=true) public List<ModelPromotionApproval> history(){return approvals.findAllByOrderByRequestedAtDescIdDesc();}
  public ModelPromotionApproval request(Provider provider,String version,Long seasonId,int minimumSampleSize,String requester,String reason) {
    return approvals.save(new ModelPromotionApproval(provider,version,seasonId,minimumSampleSize,requester,reason,Instant.now(clock)));
  }
  public ModelPromotionApproval approve(Long id,String reviewer,String reason){ModelPromotionApproval a=lock(id);a.approve(reviewer,reason,Instant.now(clock));return approvals.save(a);}
  public ModelPromotionApproval reject(Long id,String reviewer,String reason){ModelPromotionApproval a=lock(id);a.reject(reviewer,reason,Instant.now(clock));return approvals.save(a);}
  public ModelRegistryApplicationService.ModelPromotionResult execute(Long id) {
    ModelPromotionApproval a=lock(id);
    if(a.getStatus()!=ModelPromotionApprovalStatus.APPROVED) throw new IllegalStateException("Promotion requires an independently approved request");
    var result=registry.promote(a.getProvider(),a.getModelVersion(),a.getSeasonId(),a.getMinimumSampleSize(),a.getReviewedBy(),"Approved promotion request #"+a.getId()+": "+a.getReviewReason());
    a.complete(Instant.now(clock)); approvals.save(a); return result;
  }
  private ModelPromotionApproval lock(Long id){if(id==null||id<=0)throw new IllegalArgumentException("approvalId must be positive");return approvals.findByIdForUpdate(id).orElseThrow(()->new IllegalArgumentException("Promotion approval request was not found"));}
}
