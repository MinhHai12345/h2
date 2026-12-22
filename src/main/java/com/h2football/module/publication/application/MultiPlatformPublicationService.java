package com.h2football.module.publication.application;
import com.h2football.module.content.application.*;import com.h2football.module.content.domain.model.*;
import com.h2football.module.content.domain.repository.ContentDraftRepository;
import com.h2football.module.publication.domain.model.Publication;
import java.time.Clock;import java.time.Instant;import java.util.List;
import org.slf4j.Logger;import org.slf4j.LoggerFactory;import org.springframework.stereotype.Service;
@Service
public class MultiPlatformPublicationService {
 private static final Logger log=LoggerFactory.getLogger(MultiPlatformPublicationService.class);
 private final ContentDraftRepository drafts;private final ContentDraftReadinessService readiness;private final PublicationStateService state;
 private final PublicationChannelAdapterRegistry adapters;private final ChannelContentFormatter formatter;private final PublicationRetryPolicy retryPolicy;private final Clock clock;
 public MultiPlatformPublicationService(ContentDraftRepository d,ContentDraftReadinessService r,PublicationStateService s,
   PublicationChannelAdapterRegistry a,ChannelContentFormatter f,PublicationRetryPolicy retryPolicy,Clock clock){
  drafts=d;readiness=r;state=s;adapters=a;formatter=f;this.retryPolicy=retryPolicy;this.clock=clock;
 }
 public Publication publish(Long draftId,PublicationPlatform platform,String destination){
  if(draftId==null||draftId<=0||platform==null||destination==null||destination.isBlank())throw new IllegalArgumentException("Draft, platform and destination are required");
  String normalized=destination.trim();String identity=platform==PublicationPlatform.TELEGRAM?normalized:platform.name()+":"+normalized;
  if(identity.length()>160)throw new IllegalArgumentException("Platform destination is too long");
  ContentDraft draft=drafts.findById(draftId).orElseThrow(()->new ContentDraftNotFoundException(draftId));
  if(draft.getStatus()!=ContentDraftStatus.APPROVED)throw new IllegalStateException("Only approved drafts can be published");
  ContentDraftReadinessService.ReadinessResult ready=readiness.evaluate(draft);
  if(!ready.ready())throw new IllegalStateException("Draft is not ready for publication: "+String.join(",",ready.blockers()));
  PublicationChannelAdapter adapter=adapters.require(platform);
  if(!adapter.isConfigured())throw new IllegalStateException(platform+" publication adapter is not configured or its API capability is gated");
  PublicationStateService.BeginAttemptResult begin=state.beginAttempt(draft,identity);
  if(!begin.shouldSend())return state.get(begin.publicationId());
  PublicationContent source=new PublicationContent(draft.getTitle(),draft.getBody(),null);
  PublicationContent formatted=new PublicationContent(source.title(),source.body(),null,formatter.format(platform,source));
  PublicationDeliveryResult delivery;
  try{delivery=adapter.publish(normalized,formatted);
   if(delivery==null)delivery=new PublicationDeliveryResult(PublicationDeliveryResult.Outcome.DELIVERY_UNKNOWN,null,null,"EMPTY_PROVIDER_RESULT","Provider adapter returned no result");
  }catch(RuntimeException ex){log.warn("Publication provider outcome is unknown: publicationId={}, platform={}",begin.publicationId(),platform,ex);
   delivery=new PublicationDeliveryResult(PublicationDeliveryResult.Outcome.DELIVERY_UNKNOWN,null,null,"PROVIDER_TRANSPORT_UNKNOWN","No definitive provider response was received");}
  state.completeExternalAttempt(begin.publicationId(),begin.attemptNumber(),platform,delivery);
  if(delivery.outcome()==PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE){
   PublicationRetryPolicy.Decision decision=retryPolicy.evaluate(begin.attemptNumber(),delivery,Instant.now(clock));
   if(decision.retryAllowed())state.scheduleRetry(begin.publicationId(),begin.attemptNumber(),decision.retryAt());
  }
  return state.get(begin.publicationId());
 }
 public int publishDueRetries(int limit){
  if(limit<1||limit>100)throw new IllegalArgumentException("limit must be between 1 and 100");
  List<Publication> due=state.findDueRetries(Instant.now(clock),limit);int processed=0;
  for(Publication p:due){
   try{
    PublicationPlatform platform=PublicationPlatform.valueOf(p.getProviderPlatform());
    String identity=p.getChannelId();String prefix=platform.name()+":";
    String destination=identity.startsWith(prefix)?identity.substring(prefix.length()):identity;
    publish(p.getDraft().getId(),platform,destination);processed++;
   }catch(RuntimeException ex){log.error("Scheduled publication retry failed for publicationId={}",p.getId(),ex);}
  }
  return processed;
 }
}
