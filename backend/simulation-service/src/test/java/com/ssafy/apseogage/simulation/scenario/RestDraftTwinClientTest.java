package com.ssafy.apseogage.simulation.scenario;
import static org.assertj.core.api.Assertions.*;
import com.ssafy.apseogage.simulation.scenario.application.*;
import com.ssafy.apseogage.simulation.scenario.infrastructure.RestDraftTwinClient;
import com.ssafy.apseogage.simulation.scenario.application.ScenarioStorageService.Scope;
import com.sun.net.httpserver.HttpServer;
import java.net.*;import java.nio.charset.StandardCharsets;import java.util.*;
import org.junit.jupiter.api.*;
import tools.jackson.databind.json.JsonMapper;
class RestDraftTwinClientTest {
    HttpServer server;RestDraftTwinClient client;int calls;String snapshot,view,reference;List<String> paths;
    @BeforeEach void setup() throws Exception {
        calls=0;paths=new ArrayList<>();view="{\"twinVersion\":14,\"simulationReady\":true}";
        snapshot="{\"businessId\":77,\"storeId\":42,\"twinVersionId\":88,\"versionNo\":14}";
        reference=snapshot;
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/internal",ex->{calls++;paths.add(ex.getRequestURI().toString());
            assertThat(ex.getRequestHeaders().getFirst("X-User-Id")).isEqualTo("7");
            assertThat(ex.getRequestHeaders().getFirst("X-Business-Id")).isEqualTo("77");
            assertThat(ex.getRequestHeaders().getFirst("X-Store-Id")).isEqualTo("42");
            String body=ex.getRequestURI().getPath().contains("twin-views")?view:ex.getRequestURI().getPath().contains("references")?reference:snapshot;
            byte[] bytes=body.getBytes(StandardCharsets.UTF_8);ex.getResponseHeaders().add("Content-Type","application/json");
            ex.sendResponseHeaders(200,bytes.length);ex.getResponseBody().write(bytes);ex.close();});server.start();
        client=new RestDraftTwinClient("http://127.0.0.1:"+server.getAddress().getPort(),JsonMapper.builder().build());
    }
    @AfterEach void stop(){server.stop(0);}
    @Test void latestIsResolvedThenExactSnapshotIsVerified(){
        assertThat(client.resolve(new Scope(7,77,42),null)).isEqualTo(new DraftTwinPort.Basis(77,42,88,14));
        assertThat(paths).containsExactly("/internal/twin-views/current","/internal/twins/77/versions/14");
    }
    @Test void incompleteReadinessBlocksBeforeSnapshot(){view=view.replace("true","false");
        assertThatThrownBy(()->client.resolve(new Scope(7,77,42),14L)).isInstanceOf(com.ssafy.apseogage.simulation.common.error.BusinessException.class);
        assertThat(calls).isEqualTo(1);
    }
    @Test void mismatchedScopeOrVersionAndFractionalIdsAreRejected(){
        for(String bad:List.of(snapshot.replace("77","999"),snapshot.replace("14","13"),snapshot.replace("88","88.5"))){
            snapshot=bad;assertThatThrownBy(()->client.resolve(new Scope(7,77,42),14L)).isInstanceOf(com.ssafy.apseogage.simulation.common.error.BusinessException.class);
        }
    }
    @Test void existingReferenceCanBeReadWithoutSimulationReadiness(){view=view.replace("true","false");
        assertThat(client.reference(new Scope(7,77,42),88).versionNo()).isEqualTo(14);
        assertThat(paths).containsExactly("/internal/twin-version-references/88");
    }
}
