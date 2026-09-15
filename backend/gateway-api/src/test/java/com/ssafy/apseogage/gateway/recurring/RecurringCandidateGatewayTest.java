package com.ssafy.apseogage.gateway.recurring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.ssafy.apseogage.gateway.auth.application.PermissionLookup;
import com.ssafy.apseogage.gateway.auth.application.UserPermissions;
import com.ssafy.apseogage.gateway.auth.web.GatewayAuthenticationFilter;
import com.ssafy.apseogage.gateway.auth.web.GatewayUserContext;
import com.ssafy.apseogage.gateway.common.error.GlobalExceptionHandler;
import com.ssafy.apseogage.gateway.common.web.RequestIdFilter;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

class RecurringCandidateGatewayTest {
	private HttpServer server;
	private MockMvc mvc;
	private int calls;
	private int statusCode;
	private String response;
	private String path;
	private String query;
	private String body;
	private Map<String, List<String>> headers;
	private final String base = "/api/v1/businesses/biz_own/stores/str_own/recurring-candidates";

	@BeforeEach
	void setUp() throws Exception {
		calls = 0;
		statusCode = 200;
		response = "{}";
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/internal", exchange -> {
			calls++;
			path = exchange.getRequestURI().getPath();
			query = exchange.getRequestURI().getQuery();
			headers = new HashMap<>(exchange.getRequestHeaders());
			body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
			byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(statusCode, bytes.length);
			exchange.getResponseBody().write(bytes);
			exchange.close();
		});
		server.start();
		PermissionLookup lookup = mock(PermissionLookup.class);
		when(lookup.of(eq("usr_own"), any())).thenReturn(new UserPermissions("usr_own", 7L, List.of(
				new UserPermissions.BusinessAccess("biz_own", "name", "OWNER", "str_own", List.of("str_own"), 0, 31L, Map.of("str_own", 41L)))));
		mvc = MockMvcBuilders.standaloneSetup(new RecurringCandidateGatewayController(new GatewayUserContext(lookup),
				new RestRecurringCandidateClient("http://127.0.0.1:" + server.getAddress().getPort(), JsonMapper.builder().build())))
				.setControllerAdvice(new GlobalExceptionHandler(Clock.systemUTC()))
				.addFilters(new RequestIdFilter()).build();
	}

	@AfterEach void tearDown() { server.stop(0); }

	@Test
	void listUsesVerifiedScopeAndIgnoresForgedInternalHeaders() throws Exception {
		response = "{\"content\":[],\"page\":{\"number\":0}}";
		mvc.perform(get(base).param("status", "DETECTED").param("page", "2").param("size", "30")
				.requestAttr(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE, "usr_own")
				.header("X-User-Id", "999").header("X-Business-Id", "999").header("X-Store-Id", "999"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.page.number").value(0));
		assertThat(path).isEqualTo("/internal/stores/41/recurring-candidates");
		assertThat(query).contains("status=DETECTED", "page=2", "size=30");
		assertThat(headers.get("X-user-id")).containsExactly("7");
		assertThat(headers.get("X-business-id")).containsExactly("31");
		assertThat(headers.get("X-store-id")).containsExactly("41");
		assertThat(headers.get("X-internal-caller")).containsExactly("gateway-api");
	}

	@Test
	void foreignStoreNeverReachesFinancial() throws Exception {
		mvc.perform(get("/api/v1/businesses/biz_own/stores/str_other/recurring-candidates")
				.requestAttr(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE, "usr_own"))
				.andExpect(status().isNotFound());
		assertThat(calls).isZero();
	}

	@Test
	void malformedStatusNeverChangesTheInternalQuery() throws Exception {
		mvc.perform(get(base).param("status", "DETECTED&size=100")
				.requestAttr(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE, "usr_own"))
				.andExpect(status().isBadRequest());
		assertThat(calls).isZero();
	}

	@Test
	void bulkPreservesKeyAndPartialFailureBody() throws Exception {
		String key = "4e2b8c1a-7f3d-4b21-9c8e-1a2b3c4d5e6f";
		response = "{\"confirmedCount\":1,\"failedCount\":1,\"failures\":[{\"candidateId\":\"rp_two\",\"reason\":\"ALREADY_PROCESSED\"}],\"twinRebuildRequired\":true}";
		mvc.perform(post(base + "/bulk-confirm").header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON)
				.content("{\"candidateIds\":[\"rp_one\",\"rp_two\"],\"status\":\"CONFIRMED\"}")
				.requestAttr(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE, "usr_own"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.failedCount").value(1))
				.andExpect(jsonPath("$.twinRebuildRequired").value(true));
		assertThat(path).isEqualTo("/internal/stores/41/recurring-candidates/bulk-confirm");
		assertThat(headers.get("Idempotency-key")).containsExactly(key);
		assertThat(body).contains("rp_one", "CONFIRMED");
	}

	@Test
	void candidateErrorKeepsPublicCodeAndInternalRawMessageNeverLeaks() throws Exception {
		statusCode = 409;
		response = "{\"code\":\"CANDIDATE_ALREADY_PROCESSED\",\"message\":\"private SQL detail\"}";
		mvc.perform(patch(base + "/rp_one").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CONFIRMED\"}")
				.requestAttr(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE, "usr_own"))
				.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CANDIDATE_ALREADY_PROCESSED"))
				.andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("private SQL"))));
	}
}
