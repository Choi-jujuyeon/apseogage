package com.ssafy.apseogage.simulation.scenario.infrastructure;

import static org.assertj.core.api.Assertions.*;
import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.scenario.application.ScenarioStorageService.Scope;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

class SavedReevaluationTwinClientTest {
 private final ObjectMapper mapper=new ObjectMapper();
 private final Scope scope=new Scope(7,31,41);
 private ObjectNode frozen() {return (ObjectNode)mapper.readTree("""
  {"twinVersion":18,"simulationReady":false,"readiness":{"monthly":true},"minimumReserveAmount":999,
   "assumptionVersion":"approved-1","forecastBasis":{"modelVersion":"forecast-1"},"asOf":"2026-09-17T09:00:00+09:00"}
  """);}
 private ObjectNode computed() {
  var node=(ObjectNode)mapper.readTree("""
   {"businessId":31,"storeId":41,"twinVersion":18,"status":"SUCCEEDED","inputVersion":2,
    "minimumReserveAmount":999,"assumptionVersion":"approved-1","modelVersion":"forecast-1","asOf":"2026-09-17T00:00:00Z"}
   """);
  var months=node.putArray("monthly");for(int i=0;i<12;i++)months.addObject();return node;
 }
 @Test void financialPartialFlagDoesNotOverrideMatchingCompletedEngineResult() {
  assertThatCode(()->SavedReevaluationTwinClient.requireReady(scope,18,frozen(),computed())).doesNotThrowAnyException();
 }
 @Test void pendingCalculationAndUnapprovedInputsRemainNotReady() {
  var pending=computed().put("status","PENDING");
  assertThatThrownBy(()->SavedReevaluationTwinClient.requireReady(scope,18,frozen(),pending))
   .isInstanceOf(BusinessException.class).satisfies(e->assertThat(((BusinessException)e).errorCode().name()).isEqualTo("TWIN_NOT_READY"));
  var input=frozen();input.withObject("readiness").put("monthly",false);
  assertThatThrownBy(()->SavedReevaluationTwinClient.requireReady(scope,18,input,computed())).isInstanceOf(BusinessException.class);
 }
 @Test void mismatchedScopeVersionReserveAndProvenanceCannotPassReadiness() {
  for(String field:new String[]{"businessId","storeId","twinVersion","minimumReserveAmount","inputVersion"}) {
   var invalid=computed().put(field,12345);
   assertThatThrownBy(()->SavedReevaluationTwinClient.requireReady(scope,18,frozen(),invalid)).isInstanceOf(BusinessException.class);
  }
  for(String field:new String[]{"asOf","modelVersion","assumptionVersion"}) {
   var invalid=computed().put(field,"different");
   assertThatThrownBy(()->SavedReevaluationTwinClient.requireReady(scope,18,frozen(),invalid)).isInstanceOf(BusinessException.class);
  }
 }
}
