package com.ssafy.apseogage.gateway.scenario;
import static org.assertj.core.api.Assertions.*;
import com.sun.net.httpserver.HttpServer;import java.net.*;import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.*;import tools.jackson.databind.json.JsonMapper;
class RestScenarioSimulationJobTest {
    HttpServer server;RestScenarioSimulationClient client;String body;
    @BeforeEach void setup()throws Exception{
        body="{\"storeId\":42,\"scenarioId\":\"scn_one\",\"job\":{\"jobId\":\"job_one\",\"type\":\"SIMULATION\",\"status\":\"FAILED\",\"scenarioVersion\":3,\"twinVersion\":14,\"progress\":null,\"error\":{\"code\":\"TWIN_SERVICE_UNAVAILABLE\",\"message\":\"secret credential\",\"retryable\":true},\"resultRef\":null,\"internalPk\":99}}";
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/internal/public-simulation-jobs",ex->{
            assertThat(ex.getRequestHeaders().getFirst("X-User-Id")).isEqualTo("7");
            byte[] b=body.getBytes(StandardCharsets.UTF_8);ex.getResponseHeaders().add("Content-Type","application/json");ex.sendResponseHeaders(200,b.length);ex.getResponseBody().write(b);ex.close();});server.start();
        client=new RestScenarioSimulationClient("http://127.0.0.1:"+server.getAddress().getPort(),JsonMapper.builder().build());
    }
    @AfterEach void close(){server.stop(0);}
    @Test void scopedEnvelopeProjectsNoInternalFieldsOrUpstreamMessage(){
        var r=client.job(new RestScenarioSimulationClient.Scope(7,77,null,"trace"),"job_one");
        assertThat(r.storeId()).isEqualTo(42);assertThat(r.scenarioId()).isEqualTo("scn_one");
        assertThat(r.body().toString()).doesNotContain("secret","internalPk","storeId");
    }
    @Test void mismatchedIdentityFailsClosed(){body=body.replace("job_one","job_other");
        assertThatThrownBy(()->client.job(new RestScenarioSimulationClient.Scope(7,77,null,"trace"),"job_one")).isInstanceOf(com.ssafy.apseogage.gateway.common.error.BusinessException.class);
    }
}
