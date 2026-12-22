package com.h2football.module.publication.infrastructure;
import com.fasterxml.jackson.databind.JsonNode;
import com.h2football.module.publication.application.*;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;
/** Publishes text posts to a Facebook Page using the Page Feed Graph API. */
@Component
public class FacebookPagePublicationAdapter implements PublicationChannelAdapter {
 private final WebClient client;private final String pageAccessToken;private final String graphVersion;private final Duration timeout;
 public FacebookPagePublicationAdapter(WebClient.Builder builder,
   @Value("${app.social.facebook.page-access-token:}") String token,
   @Value("${app.social.facebook.graph-version:v27.0}") String version,
   @Value("${app.social.facebook.timeout-millis:15000}") long timeoutMillis){
  client=builder.build();pageAccessToken=token;graphVersion=version;timeout=Duration.ofMillis(Math.max(1000,timeoutMillis));
 }
 @Override public PublicationPlatform platform(){return PublicationPlatform.FACEBOOK;}
 @Override public boolean isConfigured(){return pageAccessToken!=null&&!pageAccessToken.isBlank()&&graphVersion!=null&&graphVersion.matches("v[0-9]+\\.[0-9]+");}
 @Override public PublicationDeliveryResult publish(String pageId,PublicationContent content){
  if(!isConfigured()||pageId==null||pageId.isBlank())return new PublicationDeliveryResult(
    PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE,null,null,"FACEBOOK_NOT_CONFIGURED","Page access token, Graph API version or Page id is missing");
  try{
   return client.post().uri("https://graph.facebook.com/"+graphVersion+"/"+pageId+"/feed")
    .bodyValue(new PageFeedRequest(content.plainText(),pageAccessToken))
    .exchangeToMono(response->response.bodyToMono(JsonNode.class)
      .defaultIfEmpty(com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode())
      .map(body->toResult(response.statusCode(),body)))
    .onErrorResume(WebClientRequestException.class,error->Mono.just(new PublicationDeliveryResult(
      PublicationDeliveryResult.Outcome.DELIVERY_UNKNOWN,null,null,"FACEBOOK_TRANSPORT_UNKNOWN",
      "Connection ended without a definitive provider response"))).block(timeout);
  }catch(RuntimeException ex){return new PublicationDeliveryResult(PublicationDeliveryResult.Outcome.DELIVERY_UNKNOWN,
    null,null,"FACEBOOK_TRANSPORT_UNKNOWN","Connection ended without a definitive provider response");}
 }
 private PublicationDeliveryResult toResult(HttpStatusCode status,JsonNode body){
  Integer http=status.value();String id=body.path("id").asText(null);
  if(status.is2xxSuccessful()&&id!=null&&!id.isBlank())return new PublicationDeliveryResult(
    PublicationDeliveryResult.Outcome.DELIVERED,id,http,null,"Facebook Page accepted the post");
  boolean definitive=status.is4xxClientError();String code=body.path("error").path("code").isNumber()
    ?"FACEBOOK_"+body.path("error").path("code").asInt():"FACEBOOK_HTTP_"+http;
  String message=body.path("error").path("message").asText("Facebook Graph API returned no post id");
  if(message.length()>450)message=message.substring(0,450);
  return new PublicationDeliveryResult(definitive?PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE:
    PublicationDeliveryResult.Outcome.DELIVERY_UNKNOWN,null,http,code,message);
 }
 private record PageFeedRequest(String message,String access_token){}
}
