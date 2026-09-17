package com.ssafy.apseogage.financial.transaction;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.financial.PostgresTestSupport;
import com.ssafy.apseogage.financial.RedisTestSupport;
import com.ssafy.apseogage.financial.twin.application.TwinVersionWriter;
import com.ssafy.apseogage.financial.twin.domain.TwinScope;
import java.net.URI;
import java.net.http.*;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Domain fixture acceptance, deliberately distinct from Seed 1.1.0 or public worker E2E. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({PostgresTestSupport.class, RedisTestSupport.class})
class TransactionTwinPropagationTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired TwinVersionWriter writer;
    @Autowired Clock clock;
    final HttpClient http = HttpClient.newHttpClient();

    @Test void correctionExclusionAndRestorationReachNewAnalysisButPreserveHistory() throws Exception {
        long scope = 4501701;
        String id = "cfe_" + UUID.randomUUID();
        var observed = clock.instant().minusSeconds(60).atOffset(java.time.ZoneOffset.UTC);
        long event = jdbc.queryForObject("""
                INSERT INTO financial.cash_flow_event(business_id,store_id,event_type,direction,amount,flow_status,
                  occurred_at,category,source_type,affects_cash_balance,is_excluded,is_one_time,
                  created_at,updated_at,classification_source,user_confirmed,review_status,public_id)
                VALUES(?,?,'BANK_TRANSACTION','OUT',7300,'OBSERVED',?,'UNKNOWN','BANK',true,false,false,
                  ?,?,'UNCLASSIFIED',false,'NEEDS_REVIEW',?) RETURNING cash_flow_event_id
                """, Long.class, scope, scope, observed, observed, observed, id);
        var twinScope = new TwinScope(scope, scope);
        var first = writer.create(twinScope, "INITIAL_SYNC");
        JsonNode history = get(scope, "/internal/twin-views/versions/1");
        assertThat(history.path("diagnostic").path("transactionCount").asInt()).isEqualTo(1);

        patch(scope, id, "{\"applyScope\":\"THIS_ONLY\",\"category\":\"MATERIAL_COST\"}");
        assertThat(get(scope, "/internal/twin-views/current").path("twinVersion").asLong()).isEqualTo(1);
        var corrected = writer.refresh(twinScope).orElseThrow();
        assertThat(corrected.versionNo()).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT category FROM financial.financial_twin_cash_flow WHERE twin_version_id=? AND source_cash_flow_event_id=?",
                String.class, corrected.twinVersionId(), event)).isEqualTo("MATERIAL_COST");
        var second = get(scope, "/internal/twin-views/versions/2");
        assertThat(second.path("diagnostic").path("unclassifiedCount").asInt()).isZero();
        var basis = get(scope, "/internal/twin-views/baseline?twinVersion=2&include=monthly");
        assertThat(basis.path("currentMonthBasis").path("actualCashOut").asLong()).isEqualTo(7300);

        patch(scope, id, "{\"applyScope\":\"THIS_ONLY\",\"excluded\":true,\"excludeReason\":\"PERSONAL\"}");
        var excluded = writer.refresh(twinScope).orElseThrow();
        assertThat(excluded.versionNo()).isEqualTo(3);
        assertThat(excluded.cashFlowCount()).isZero();
        var third = get(scope, "/internal/twin-views/current");
        assertThat(third.path("diagnostic").path("transactionCount").asInt()).isZero();
        // With no remaining evidence, the existing partial analysis must keep unknown values null.
        assertThat(get(scope, "/internal/twin-views/baseline?include=monthly")
                .path("currentMonthBasis").path("actualCashOut").isNull()).isTrue();
        assertThat(get(scope, "/internal/twin-views/versions/1")).isEqualTo(history);
        assertThat(get(scope, "/internal/twin-views/versions/2")).isEqualTo(second);
        assertThat(get(scope, "/internal/twin-views/baseline?twinVersion=2&include=monthly")).isEqualTo(basis);
        assertThat(jdbc.queryForObject("SELECT category FROM financial.financial_twin_cash_flow WHERE twin_version_id=? AND source_cash_flow_event_id=?",
                String.class, first.twinVersionId(), event)).isEqualTo("UNKNOWN");

        patch(scope, id, "{\"applyScope\":\"THIS_ONLY\",\"excluded\":false}");
        assertThat(writer.refresh(twinScope).orElseThrow().versionNo()).isEqualTo(4);
        assertThat(get(scope, "/internal/twin-views/baseline?include=monthly")
                .path("currentMonthBasis").path("actualCashOut").asLong()).isEqualTo(7300);
        assertThat(writer.refresh(twinScope)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM financial.cash_flow_event WHERE cash_flow_event_id=?",
                Integer.class, event)).isEqualTo(1);
    }

    private void patch(long scope, String id, String body) throws Exception {
        var response = http.send(request(scope, "/internal/stores/" + scope + "/transactions/" + id)
                .header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(json.readTree(response.body()).path("twinRebuildRequired").asBoolean()).isTrue();
    }

    private JsonNode get(long scope, String path) throws Exception {
        var response = http.send(request(scope, path).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return json.readTree(response.body());
    }

    private HttpRequest.Builder request(long scope, String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("X-Business-Id", Long.toString(scope)).header("X-Store-Id", Long.toString(scope))
                .header("X-User-Id", "1").header("X-Internal-Caller", "gateway-api");
    }
}
