package com.ssafy.apseogage.gateway.scenario;
import static org.mockito.Mockito.*;import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.ssafy.apseogage.gateway.auth.application.*;import com.ssafy.apseogage.gateway.auth.web.*;
import com.ssafy.apseogage.gateway.common.error.*;import com.ssafy.apseogage.gateway.common.web.RequestIdFilter;
import com.ssafy.apseogage.gateway.importfile.*;import com.ssafy.apseogage.gateway.twin.*;
import java.time.Clock;import java.util.*;import org.junit.jupiter.api.*;import org.springframework.test.web.servlet.*;import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;
class SimulationJobRoutingTest {
    MockMvc mvc;RestDeliveryImportClient imports;RestTwinClient twins;RestScenarioSimulationClient simulations;
    @BeforeEach void setup(){
        var p=mock(PermissionLookup.class);when(p.of(eq("usr_own"),any())).thenReturn(new UserPermissions("usr_own",7L,List.of(new UserPermissions.BusinessAccess("biz_own","n","OWNER","str_own",List.of("str_own"),0,77L,Map.of("str_own",42L)))));
        imports=mock(RestDeliveryImportClient.class);twins=mock(RestTwinClient.class);simulations=mock(RestScenarioSimulationClient.class);
        when(imports.job(any(),eq("job_one"))).thenThrow(new BusinessException(ErrorCode.JOB_NOT_FOUND));
        when(twins.job(any(),eq("job_one"))).thenThrow(new BusinessException(ErrorCode.JOB_NOT_FOUND));
        var c=new DeliveryImportGatewayController(new GatewayUserContext(p),imports,twins);c.simulationClient(simulations);
        mvc=MockMvcBuilders.standaloneSetup(c).setControllerAdvice(new GlobalExceptionHandler(Clock.systemUTC())).addFilters(new RequestIdFilter()).build();
    }
    @Test void onlyConfirmedAbsenceFallsThroughAndStoreIdsBecomePublic()throws Exception{
        var body=JsonMapper.builder().build().createObjectNode().put("jobId","job_one").put("scenarioVersion",3).put("twinVersion",14);
        when(simulations.job(any(),eq("job_one"))).thenReturn(new RestScenarioSimulationClient.ScopedJob(42,"scn_one",body));
        mvc.perform(get("/api/v1/businesses/biz_own/jobs/job_one").requestAttr(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE,"usr_own"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.storeId").value("str_own")).andExpect(jsonPath("$.scenarioId").value("scn_one"));
    }
    @Test void upstreamFailureAndForeignStoreDoNotFallThrough()throws Exception{
        when(twins.job(any(),eq("job_one"))).thenThrow(new BusinessException(ErrorCode.SERVICE_UNAVAILABLE));
        mvc.perform(get("/api/v1/businesses/biz_own/jobs/job_one").requestAttr(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE,"usr_own")).andExpect(status().isServiceUnavailable());
        verifyNoInteractions(simulations);
    }
    @Test void anotherStoreSimulationIsHidden()throws Exception{
        when(simulations.job(any(),eq("job_one"))).thenReturn(new RestScenarioSimulationClient.ScopedJob(99,"scn_one",JsonMapper.builder().build().createObjectNode()));
        mvc.perform(get("/api/v1/businesses/biz_own/jobs/job_one").requestAttr(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE,"usr_own")).andExpect(status().isNotFound());
    }
}
