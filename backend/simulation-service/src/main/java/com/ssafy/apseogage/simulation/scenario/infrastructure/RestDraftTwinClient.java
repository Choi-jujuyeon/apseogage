package com.ssafy.apseogage.simulation.scenario.infrastructure;

import com.ssafy.apseogage.simulation.scenario.application.*;
import com.ssafy.apseogage.simulation.scenario.application.ScenarioStorageService.Scope;
import com.ssafy.apseogage.simulation.common.error.*;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import org.slf4j.MDC;
import tools.jackson.databind.*;

/** Read readiness then pin one exact Financial version; never infer a PK from versionNo. */
@Component
public class RestDraftTwinClient implements DraftTwinPort {
    private final RestClient client;private final ObjectMapper mapper;
    private final com.ssafy.apseogage.simulation.baseline.application.BaselineCalculationService calculations;
    public RestDraftTwinClient(@Value("${apseogage.financial.base-url}") String baseUrl,ObjectMapper mapper,com.ssafy.apseogage.simulation.baseline.application.BaselineCalculationService calculations){
        var factory=new JdkClientHttpRequestFactory(java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));client=RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();this.mapper=mapper;this.calculations=calculations;
    }
    public Basis resolve(Scope scope,Long requestedVersion){
        JsonNode view=get(scope,requestedVersion==null?"/internal/twin-views/current":"/internal/twin-views/versions/"+requestedVersion);
        long version=positive(view,"twinVersion");
        if(requestedVersion!=null && version!=requestedVersion)throw unavailable();
        if(!view.path("simulationReady").isBoolean())throw unavailable();
        JsonNode frozen=get(scope,"/internal/twin-views/baseline?twinVersion="+version);
        JsonNode computed=calculations.response(calculations.result(scope.businessId(),scope.storeId(),version));
        requireReady(scope,version,frozen,computed);
        Basis basis=basis(scope,get(scope,"/internal/twins/"+scope.businessId()+"/versions/"+version));
        if(basis.versionNo()!=version)throw unavailable();return basis;
    }
    public Basis reference(Scope scope,long id){
        if(id<=0)throw unavailable();
        Basis basis=basis(scope,get(scope,"/internal/twin-version-references/"+id));
        if(basis.internalVersionId()!=id)throw unavailable();return basis;
    }
    private Basis basis(Scope scope,JsonNode node){
        long business=positive(node,"businessId"),store=positive(node,"storeId");
        if(business!=scope.businessId() || store!=scope.storeId())throw unavailable();
        return new Basis(business,store,positive(node,"twinVersionId"),positive(node,"versionNo"));
    }
    private JsonNode get(Scope scope,String path){
        String trace=MDC.get("requestId");if(trace==null)trace=UUID.randomUUID().toString();
        try{
            var r=client.get().uri(path).header("X-User-Id",Long.toString(scope.userId()))
                .header("X-Business-Id",Long.toString(scope.businessId())).header("X-Store-Id",Long.toString(scope.storeId()))
                .header("X-Internal-Caller","simulation-service").header("X-Request-Id",trace).retrieve().toEntity(String.class);
            if(r.getStatusCode().value()!=200 || r.getBody()==null)throw unavailable();
            JsonNode n=mapper.readTree(r.getBody());if(n==null || !n.isObject())throw unavailable();return n;
        }catch(HttpClientErrorException e){
            if(e.getStatusCode().value()==404)throw BusinessException.notFound();
            if(e.getStatusCode().value()==409)throw new BusinessException(ErrorCode.TWIN_NOT_READY);
            throw unavailable();
        }catch(BusinessException e){throw e;}catch(RuntimeException e){throw unavailable();}
    }
 static void requireReady(Scope scope,long version,JsonNode frozen,JsonNode computed) {
  if(!frozen.path("readiness").path("monthly").asBoolean(false)
          || !"SUCCEEDED".equals(computed.path("status").asString()))throw new BusinessException(ErrorCode.TWIN_NOT_READY);
  boolean same=integer(computed,"businessId",scope.businessId()) && integer(computed,"storeId",scope.storeId())
          && integer(computed,"twinVersion",version) && integer(frozen,"twinVersion",version)
          && sameInputProvenance(frozen,computed)
          && sameInteger(frozen.path("minimumReserveAmount"),computed.path("minimumReserveAmount"))
          && frozen.path("assumptionVersion").isString() && frozen.path("assumptionVersion").equals(computed.path("assumptionVersion"))
          && frozen.path("forecastBasis").path("modelVersion").isString()
          && frozen.path("forecastBasis").path("modelVersion").equals(computed.path("modelVersion"))
          && computed.path("monthly").isArray() && computed.path("monthly").size()==12;
  try {same &= java.time.OffsetDateTime.parse(frozen.path("asOf").asString()).toInstant()
          .equals(java.time.OffsetDateTime.parse(computed.path("asOf").asString()).toInstant());}
  catch(RuntimeException malformed){same=false;}
  if(!same)throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
 }
 static boolean sameInputProvenance(JsonNode frozen,JsonNode computed) {
  if(frozen.hasNonNull("estimationProvenance")) return integer(frozen,"inputVersion",3) && integer(computed,"inputVersion",3)
          && frozen.path("estimatedAssumptions").isObject() && !frozen.hasNonNull("assumptions")
          && integer(frozen.path("estimationProvenance"),"inputVersion",3)
          && "SYSTEM_ESTIMATED".equals(frozen.path("estimationProvenance").path("origin").asString())
          && frozen.path("estimationProvenance").equals(computed.path("estimationProvenance"));
  return (!frozen.hasNonNull("inputVersion") || integer(frozen,"inputVersion",2))
          && integer(computed,"inputVersion",2) && !computed.hasNonNull("estimationProvenance")
          && !frozen.hasNonNull("estimatedAssumptions");
 }
 private static boolean integer(JsonNode node,String field,long expected) {
  JsonNode value=node.path(field);return value.isIntegralNumber() && value.canConvertToLong() && value.longValue()==expected;
 }
 private static boolean sameInteger(JsonNode a,JsonNode b) {
  return a.isIntegralNumber() && a.canConvertToLong() && a.longValue()>=0
          && b.isIntegralNumber() && b.canConvertToLong() && a.longValue()==b.longValue();
 }

    private static long positive(JsonNode n,String field){var v=n.path(field);if(!v.isIntegralNumber() || !v.canConvertToLong() || v.longValue()<=0)throw unavailable();return v.longValue();}
    private static BusinessException unavailable(){return new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);}
}
