package com.h2football.module.analytics.api;
import com.h2football.module.analytics.application.ModelPromotionGovernanceApplicationService;
import com.h2football.module.analytics.application.ModelRegistryApplicationService.ModelPromotionResult;
import com.h2football.module.analytics.domain.model.ModelPromotionApproval;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/v1/model-governance/promotions")
public class ModelPromotionGovernanceController {
  private final ModelPromotionGovernanceApplicationService governance;
  public ModelPromotionGovernanceController(ModelPromotionGovernanceApplicationService governance){this.governance=governance;}
  @GetMapping public List<ModelPromotionApproval> history(){return governance.history();}
  @PostMapping public ResponseEntity<ModelPromotionApproval> request(@RequestBody PromotionRequest r){return ResponseEntity.status(HttpStatus.CREATED).body(governance.request(r.provider(),r.modelVersion(),r.seasonId(),r.minimumSampleSize(),r.requester(),r.reason()));}
  @PostMapping("/{id}/approve") public ModelPromotionApproval approve(@PathVariable Long id,@RequestBody ReviewRequest r){return governance.approve(id,r.reviewer(),r.reason());}
  @PostMapping("/{id}/reject") public ModelPromotionApproval reject(@PathVariable Long id,@RequestBody ReviewRequest r){return governance.reject(id,r.reviewer(),r.reason());}
  @PostMapping("/{id}/execute") public ModelPromotionResult execute(@PathVariable Long id){return governance.execute(id);}
  public record PromotionRequest(Provider provider,String modelVersion,Long seasonId,int minimumSampleSize,String requester,String reason){}
  public record ReviewRequest(String reviewer,String reason){}
}
