package com.ssafy.apseogage.gateway.cardimpact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code CARD-09} 공개 라우트.
 *
 * <p>확인하는 것은 셋이다 — 남의 매장이 Simulation 에 <b>닿지 않는가</b>, 외부에서 온
 * 범위 헤더를 그대로 흘리지 않는가, 그리고 상류 상태 코드를 계약에 있는 것으로만
 * 옮기는가.
 *
 * <p>Simulation 은 실제 HTTP 서버로 띄운다. mock 클라이언트로는 <b>헤더를 실제로 무엇을
 * 보내는지</b>를 볼 수 없고, 그게 이 계층에서 가장 틀리기 쉬운 지점이다.
 */
class CardImpactGatewayTest {

	private static final String BASE = "/api/v1/businesses/biz_own";
	private static final String PATH = BASE + "/stores/str_own/card-impact-summary";

	private static final String BODY = """
		{
		  "title": "직원 채용",
		  "effects": [
			{
			  "effectRole": "DIRECT",
			  "effectType": "ONE_TIME_EXPENSE",
			  "enabled": true,
			  "inputMode": "DIRECT",
			  "value": 1000000,
			  "valueUnit": "KRW",
			  "direction": "INCREASE",
			  "valueOperation": "DELTA",
			  "rateBasis": null,
			  "recurrence": "NONE",
			  "startOffsetMonths": 0,
			  "durationMonths": 1
			}
		  ],
		  "scheduleMode": "USER_SELECTED",
		  "executionMonths": ["2026-10"],
		  "allowedMonths": []
		}
		""";

	private HttpServer server;
	private MockMvc mvc;

	private int calls;
	private int statusCode;
	private String response;
	private String upstreamPath;
	private String upstreamBody;
	private Map<String, List<String>> upstreamHeaders;

	@BeforeEach
	void setUp() throws Exception {
		calls = 0;
		statusCode = 200;
		response = "{\"status\":\"AVAILABLE\",\"summary\":\"입력하신 1,000,000원 지출이 반영됩니다.\","
			+ "\"limitations\":[\"직접 입력 효과 설명이며 금융 예측 결과가 아닙니다.\"]}";

		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/internal", exchange -> {
			calls++;
			upstreamPath = exchange.getRequestURI().getPath();
			upstreamHeaders = new HashMap<>(exchange.getRequestHeaders());
			upstreamBody = new String(
				exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);

			byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(statusCode, bytes.length);
			exchange.getResponseBody().write(bytes);
			exchange.close();
		});
		server.start();

		PermissionLookup lookup = mock(PermissionLookup.class);
		when(lookup.of(eq("usr_own"), any())).thenReturn(new UserPermissions("usr_own", 7L,
			List.of(new UserPermissions.BusinessAccess("biz_own", "name", "OWNER", "str_own",
				List.of("str_own"), 0, 31L, Map.of("str_own", 41L)))));

		mvc = MockMvcBuilders
			.standaloneSetup(new CardImpactGatewayController(
				new GatewayUserContext(lookup),
				new RestCardImpactClient(
					"http://127.0.0.1:" + server.getAddress().getPort(),
					JsonMapper.builder().build())))
			.setControllerAdvice(new GlobalExceptionHandler(Clock.systemUTC()))
			.addFilters(new RequestIdFilter())
			.build();
	}

	@AfterEach
	void stop() {
		server.stop(0);
	}

	private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder summarize() {
		return post(PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.content(BODY)
			.requestAttr(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE, "usr_own");
	}

	@Nested
	@DisplayName("범위 판정")
	class Scope {

		@Test
		@DisplayName("판정한 내부 ID 를 헤더로 넘기고, 위조된 헤더는 무시한다")
		void forwardsResolvedIdsAndIgnoresForgedHeaders() throws Exception {
			mvc.perform(summarize()
					.header("X-Business-Id", "999")
					.header("X-Store-Id", "999")
					.header("X-User-Id", "999"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("AVAILABLE"));

			assertThat(upstreamPath).isEqualTo("/internal/stores/41/card-impact-summary");
			assertThat(upstreamHeaders.get("X-business-id")).containsExactly("31");
			assertThat(upstreamHeaders.get("X-store-id")).containsExactly("41");
			assertThat(upstreamHeaders.get("X-user-id")).containsExactly("7");
			assertThat(upstreamBody).contains("ONE_TIME_EXPENSE", "2026-10");
		}

		@Test
		@DisplayName("남의 매장은 Simulation 에 닿지 않고 404 다")
		void otherStoreNeverReachesSimulation() throws Exception {
			mvc.perform(post(BASE + "/stores/str_other/card-impact-summary")
					.contentType(MediaType.APPLICATION_JSON)
					.content(BODY)
					.requestAttr(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE, "usr_own"))
				.andExpect(status().isNotFound());

			assertThat(calls).isZero();
		}

		@Test
		@DisplayName("인증되지 않으면 Simulation 에 닿지 않고 401 이다")
		void unauthenticatedNeverReachesSimulation() throws Exception {
			mvc.perform(post(PATH)
					.contentType(MediaType.APPLICATION_JSON)
					.content(BODY))
				.andExpect(status().isUnauthorized());

			assertThat(calls).isZero();
		}
	}

	@Nested
	@DisplayName("상류 응답 변환")
	class Upstream {

		@Test
		@DisplayName("비가용 응답은 그대로 200 이다")
		void unavailablePassesThrough() throws Exception {
			response = "{\"status\":\"UNAVAILABLE\",\"summary\":null,\"limitations\":[]}";

			mvc.perform(summarize())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UNAVAILABLE"))
				.andExpect(jsonPath("$.summary").doesNotExist());
		}

		@Test
		@DisplayName("400 은 필드·사유만 옮기고 입력값은 옮기지 않는다")
		void validationErrorKeepsFieldsOnly() throws Exception {
			statusCode = 400;
			response = "{\"code\":\"VALIDATION_ERROR\",\"details\":"
				+ "[{\"field\":\"effects[0].value\",\"reason\":\"원 단위 정수여야 한다\","
				+ "\"value\":\"1000000.5\"}]}";

			String body = mvc.perform(summarize())
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andReturn().getResponse().getContentAsString();

			assertThat(body).contains("effects[0].value");
			assertThat(body).doesNotContain("1000000.5");
		}

		@Test
		@DisplayName("상류 404 는 404 로 옮긴다")
		void notFoundPassesThrough() throws Exception {
			statusCode = 404;
			response = "{\"code\":\"RESOURCE_NOT_FOUND\"}";

			mvc.perform(summarize()).andExpect(status().isNotFound());
		}

		@Test
		@DisplayName("상류 429 는 429 로 옮긴다")
		void rateLimitedPassesThrough() throws Exception {
			statusCode = 429;
			response = "{\"code\":\"RATE_LIMITED\"}";

			mvc.perform(summarize()).andExpect(status().isTooManyRequests());
		}

		@Test
		@DisplayName("상류 401 은 401 로 올리지 않는다 — 배선 오류를 재로그인 안내로 바꾸면 안 된다")
		void upstreamUnauthorizedBecomesUnavailable() throws Exception {
			statusCode = 401;
			response = "{\"code\":\"UNAUTHORIZED\"}";

			mvc.perform(summarize()).andExpect(status().isServiceUnavailable());
		}

		@Test
		@DisplayName("Simulation 이 죽으면 503 이다 — 정상인 척하지 않는다")
		void deadSimulationIsServiceUnavailable() throws Exception {
			server.stop(0);

			mvc.perform(summarize()).andExpect(status().isServiceUnavailable());
		}
	}
}
