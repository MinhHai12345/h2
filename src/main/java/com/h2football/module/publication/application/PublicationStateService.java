package com.h2football.module.publication.application;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.publication.domain.model.*;
import com.h2football.module.publication.domain.repository.*;
import java.time.Clock;import java.time.Instant;import java.util.List;
import org.springframework.data.domain.PageRequest;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;
@Service
public class PublicationStateService {
 private final PublicationRepository publications;private final PublicationAttemptRepository attempts;private final Clock clock;
 public PublicationStateService(PublicationRepository p,PublicationAttemptRepository a,Clock c){publications=p;attempts=a;clock=c;}
 @Transactional public Publication schedule(ContentDraft d,String channel,Instant at){
  if(at==null||!at.isAfter(Instant.now(clock)))throw new IllegalArgumentException("scheduledAt must be in the future");
  Publication p=publications.findForUpdate(d.getId(),channel).orElse(null);
  if(p!=null){if(p.getStatus()==PublicationStatus.SCHEDULED&&at.equals(p.getScheduledAt()))return p;
   if(p.getStatus()==PublicationStatus.CANCELLED){p.reschedule(at);return publications.save(p);}
   throw new IllegalStateException("A publication already exists for this draft and channel");}
  return publications.saveAndFlush(new Publication(d,channel,at));
 }
 @Transactional(readOnly=true) public List<Publication> findDueScheduled(Instant at,int limit){
  return publications.findAllByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(PublicationStatus.SCHEDULED,at,PageRequest.of(0,limit));}
 @Transactional(readOnly=true) public List<Publication> findDueRetries(Instant at,int limit){
  return publications.findAllByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(PublicationStatus.RETRY_WAIT,at,PageRequest.of(0,limit));}
 @Transactional public Publication scheduleRetry(Long id,int attemptNumber,Instant retryAt){
  Publication p=lockPublication(id);
  if(p.getAttemptCount()!=attemptNumber||p.getStatus()!=PublicationStatus.FAILED)throw new IllegalStateException("Only the latest definitive failure can be scheduled for retry");
  p.scheduleRetry(retryAt);return publications.save(p);
 }
 @Transactional public Publication cancelSchedule(Long id){Publication p=lockPublication(id);p.cancelSchedule();return publications.save(p);}
 @Transactional public BeginAttemptResult beginAttempt(ContentDraft d,String channel){
  Publication p=publications.findForUpdate(d.getId(),channel).orElseGet(()->publications.saveAndFlush(new Publication(d,channel)));
  if(p.getStatus()==PublicationStatus.SCHEDULED&&p.getScheduledAt()!=null&&p.getScheduledAt().isAfter(Instant.now(clock)))throw new IllegalStateException("Scheduled publication is not due yet");
  if(p.getStatus()==PublicationStatus.RETRY_WAIT&&p.getNextRetryAt()!=null&&p.getNextRetryAt().isAfter(Instant.now(clock)))throw new IllegalStateException("Publication retry is not due yet");
  if(p.getStatus()==PublicationStatus.PUBLISHED)return new BeginAttemptResult(p.getId(),0,false);
  if(p.getStatus()==PublicationStatus.DELIVERY_UNKNOWN||p.getStatus()==PublicationStatus.SENDING)throw new IllegalStateException("Publication delivery must be reconciled before another send");
  int n=p.beginAttempt();publications.saveAndFlush(p);attempts.saveAndFlush(new PublicationAttempt(p,n,Instant.now(clock)));
  return new BeginAttemptResult(p.getId(),n,true);
 }
 @Transactional public Publication completeAttempt(Long id,int n,TelegramPublishResult r){
  Publication p=lockActiveAttempt(id,n);Instant at=Instant.now(clock);
  PublicationStatus s=r.delivered()?PublicationStatus.PUBLISHED:r.definitiveFailure()?PublicationStatus.FAILED:PublicationStatus.DELIVERY_UNKNOWN;
  p.complete(s,r.messageId(),r.errorCode(),at);PublicationAttempt a=findAttempt(id,n);
  if(s==PublicationStatus.DELIVERY_UNKNOWN)a.markDeliveryUnknown(at,r.httpStatus(),r.errorCode(),r.responseSummary());
  else a.complete(toAttemptStatus(s),at,r.httpStatus(),r.messageId(),r.errorCode(),r.responseSummary());
  attempts.save(a);return publications.save(p);
 }
 @Transactional public Publication completeExternalAttempt(Long id,int n,PublicationPlatform platform,PublicationDeliveryResult r){
  Publication p=lockActiveAttempt(id,n);Instant at=Instant.now(clock);
  PublicationStatus s=switch(r.outcome()){case DELIVERED->PublicationStatus.PUBLISHED;case DEFINITIVE_FAILURE->PublicationStatus.FAILED;case DELIVERY_UNKNOWN,UNSUPPORTED->PublicationStatus.DELIVERY_UNKNOWN;};
  p.completeExternal(s,platform.name(),r.externalPostId(),r.errorCode(),at);PublicationAttempt a=findAttempt(id,n);
  if(s==PublicationStatus.DELIVERY_UNKNOWN)a.markDeliveryUnknown(at,r.httpStatus(),r.errorCode(),r.responseSummary());
  else a.completeExternal(toAttemptStatus(s),at,r.httpStatus(),platform.name(),r.externalPostId(),r.errorCode(),r.responseSummary());
  attempts.save(a);return publications.save(p);
 }
 @Transactional public Publication reconcilePublished(Long id,Long messageId,String operator,String note){
  Publication p=lockPublication(id);p.reconcilePublished(messageId,operator,note,Instant.now(clock));PublicationAttempt a=findAttempt(id,p.getAttemptCount());
  if(a.getStatus()==PublicationAttemptStatus.STARTED||a.getStatus()==PublicationAttemptStatus.DELIVERY_UNKNOWN)
   a.completeExternal(PublicationAttemptStatus.PUBLISHED,Instant.now(clock),null,"TELEGRAM",String.valueOf(messageId),null,"Manually reconciled: "+note);
  return publications.save(p);
 }
 @Transactional public Publication reconcileExternalPublished(Long id,PublicationPlatform platform,String postId,String operator,String note){
  Publication p=lockPublication(id);Instant at=Instant.now(clock);p.reconcileExternalPublished(platform.name(),postId,operator,note,at);PublicationAttempt a=findAttempt(id,p.getAttemptCount());
  if(a.getStatus()==PublicationAttemptStatus.STARTED||a.getStatus()==PublicationAttemptStatus.DELIVERY_UNKNOWN)
   a.completeExternal(PublicationAttemptStatus.PUBLISHED,at,null,platform.name(),postId,null,"Manually reconciled: "+note);
  return publications.save(p);
 }
 @Transactional public Publication reconcileNotDelivered(Long id,String operator,String reason){
  Publication p=lockPublication(id);p.reconcileNotDelivered(operator,reason,Instant.now(clock));PublicationAttempt a=findAttempt(id,p.getAttemptCount());
  if(a.getStatus()==PublicationAttemptStatus.STARTED||a.getStatus()==PublicationAttemptStatus.DELIVERY_UNKNOWN)
   a.complete(PublicationAttemptStatus.FAILED,Instant.now(clock),null,null,"MANUALLY_CONFIRMED_NOT_DELIVERED","Manually reconciled: "+reason);
  return publications.save(p);
 }
 @Transactional(readOnly=true) public Publication get(Long id){return publications.findById(id).orElseThrow(()->new PublicationNotFoundException(id));}
 @Transactional(readOnly=true) public List<PublicationAttempt> getAttempts(Long id){get(id);return attempts.findAllByPublicationIdOrderByAttemptNumberAsc(id);}
 private Publication lockPublication(Long id){return publications.findByIdForUpdate(id).orElseThrow(()->new PublicationNotFoundException(id));}
 private Publication lockActiveAttempt(Long id,int n){Publication p=lockPublication(id);if(p.getStatus()!=PublicationStatus.SENDING||p.getAttemptCount()!=n)throw new IllegalStateException("Publication attempt is no longer active");return p;}
 private PublicationAttempt findAttempt(Long id,int n){return attempts.findByPublicationIdAndAttemptNumber(id,n).orElseThrow(()->new IllegalStateException("Publication attempt record is missing"));}
 private PublicationAttemptStatus toAttemptStatus(PublicationStatus s){return switch(s){case PUBLISHED->PublicationAttemptStatus.PUBLISHED;case FAILED->PublicationAttemptStatus.FAILED;case DELIVERY_UNKNOWN->PublicationAttemptStatus.DELIVERY_UNKNOWN;default->throw new IllegalArgumentException("Unexpected publication status");};}
 public record BeginAttemptResult(Long publicationId,int attemptNumber,boolean shouldSend){}
}
