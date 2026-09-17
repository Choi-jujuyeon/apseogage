package com.ssafy.apseogage.simulation.scenario.infrastructure;
import com.ssafy.apseogage.simulation.scenario.application.ScenarioStorageService.Scope;
import com.ssafy.apseogage.simulation.common.error.*;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.*;
@Component
public class SavedReevaluationTwinClient {
 private final RestClient client;private final ObjectMapper mapper;
 public SavedReevaluationTwinClient(@Value("${apseogage.financial.base-url:http://financial-service:8081}") String url,ObjectMapper mapper){
  var factory=new SimpleClientHttpRequestFactory();factory.setConnectTimeout(Duration.ofSeconds(1));factory.setReadTimeout(Duration.ofSeconds(3));
  client=RestClient.builder().baseUrl(url).requestFactory(factory).build();this.mapper=mapper;
 }
 public long currentReadyVersion(Scope scope,String requestId){
  try{return client.get().uri("/internal/twin-views/current").header("X-Internal-Caller","simulation")
   .header("X-User-Id",""+scope.userId()).header("X-Business-Id",""+scope.businessId()).header("X-Store-Id",""+scope.storeId()).header("X-Request-Id",requestId)
   .exchange((request,response)->{
    if(response.getStatusCode().value()==404)throw BusinessException.notFound();
    if(response.getStatusCode().value()!=200)throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
    JsonNode node=mapper.readTree(response.getBody());
    if(!node.path("simulationReady").isBoolean()||!node.path("twinVersion").isIntegralNumber()||!node.path("twinVersion").canConvertToLong())throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
    if(!node.path("simulationReady").booleanValue()||node.path("twinVersion").longValue()<=0)throw new BusinessException(ErrorCode.TWIN_NOT_READY);
    return node.path("twinVersion").longValue();
   });}catch(BusinessException ex){throw ex;}catch(Exception ex){throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);}
 }
}
