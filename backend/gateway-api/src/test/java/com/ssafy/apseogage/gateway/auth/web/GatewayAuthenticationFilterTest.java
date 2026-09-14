package com.ssafy.apseogage.gateway.auth.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.gateway.auth.infrastructure.GatewayJwtVerifier;
import com.ssafy.apseogage.gateway.common.api.PublicId;
import com.ssafy.apseogage.gateway.common.error.ErrorCode;
import com.ssafy.apseogage.gateway.common.web.RequestIdFilter;
import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;

/**
 * 인증 경계의 HTTP 계약 (NFR-011 · 공통규약 §2).
 *
 * <p>{@code GatewayJwtVerifierTest} 는 토큰 판정 자체를 본다. 여기서 보는 것은
 * <b>그 판정이 실제 요청에 걸리는가</b> 다 — 어느 경로가 인증 없이 지나가는지,
 * 막았을 때 규약 §8.1 형식으로 답하는지, 뒤 단계를 부르지 않는지.
 */
class GatewayAuthenticationFilterTest {

	private static final Instant NOW = Instant.parse("2026-09-10T00:00:00Z");
	private static final Duration TTL = Duration.ofMinutes(30);
	private static final String REQUEST_ID = "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11";

	/** 인증이 필요한 경로. 공통규약 §2 의 Public 목록에 없다 (AUTH-06). */
	private static final String GUARDED = "/api/v1/users/me";

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private static KeyPair keyPair;
	private static PublicId userId;

	@BeforeAll
	static void setUpKeys() throws Exception {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		keyPair = generator.generateKeyPair();
		userId = PublicId.generate(PublicId.Prefix.USER);
	}

	// ─────────────────────────────────────────────────────────
	// 지나가는 것

	@ParameterizedTest(name = "[{index}] {0} {1}")
	@DisplayName("공통규약 §2 의 Public 엔드포인트는 토큰 없이 지나간다")
	@CsvSource({
			"GET,/api/v1/health",
			"POST,/api/v1/auth/signup",
			"POST,/api/v1/auth/login",
			"POST,/api/v1/auth/social/login",
			"POST,/api/v1/auth/token/refresh",
			"GET,/api/v1/auth/email-availability",
			"POST,/api/v1/auth/password-reset-requests",
			"POST,/api/v1/auth/password-resets"})
	void allowsPublicEndpointsWithoutToken(String method, String path) throws Exception {
		MockFilterChain chain = doFilter(request(method, path), NOW);

		assertThat(chain.getRequest()).as("뒤 단계가 호출돼야 한다").isNotNull();
	}

	@ParameterizedTest(name = "[{index}] {0}")
	@DisplayName("공개 API 가 아닌 경로는 이 필터가 판단하지 않는다")
	@CsvSource({"/actuator/health", "/v3/api-docs", "/swagger-ui.html"})
	void doesNotGuardNonApiPaths(String path) throws Exception {
		MockFilterChain chain = doFilter(request("GET", path), NOW);

		assertThat(chain.getRequest()).isNotNull();
	}

	@Test
	@DisplayName("유효한 토큰은 통과하고 사용자 공개 ID 를 요청 문맥에 남긴다")
	void acceptsValidTokenAndStoresUserId() throws Exception {
		MockHttpServletRequest request = request("GET", GUARDED);
		request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token(NOW, TTL, userId.value()));

		MockFilterChain chain = doFilter(request, NOW);

		assertThat(chain.getRequest()).isNotNull();
		assertThat(request.getAttribute(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE))
				.isEqualTo(userId);
	}

	@Test
	@DisplayName("스킴 이름은 대소문자를 구분하지 않는다 (RFC 7235 §2.1)")
	void acceptsCaseInsensitiveBearerScheme() throws Exception {
		MockHttpServletRequest request = request("GET", GUARDED);
		request.addHeader(HttpHeaders.AUTHORIZATION, "bearer " + token(NOW, TTL, userId.value()));

		assertThat(doFilter(request, NOW).getRequest()).isNotNull();
	}

	// ─────────────────────────────────────────────────────────
	// 막는 것

	@Test
	@DisplayName("토큰이 없으면 401 이고 뒤 단계를 부르지 않는다")
	void rejectsMissingAuthorizationHeader() throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();

		MockFilterChain chain = doFilter(request("GET", GUARDED), response, NOW);

		assertThat(chain.getRequest()).as("인증 실패는 뒤 단계로 넘기지 않는다").isNull();
		assertError(response, ErrorCode.UNAUTHORIZED);
	}

	@Test
	@DisplayName("context-path 뒤의 /api 요청도 인증을 우회하지 못한다")
	void guardsApiPathBehindServletContextPath() throws Exception {
		MockHttpServletRequest request = request("GET", "/gateway" + GUARDED);
		request.setContextPath("/gateway");
		MockHttpServletResponse response = new MockHttpServletResponse();

		doFilter(request, response, NOW);

		assertError(response, ErrorCode.UNAUTHORIZED);
	}

	@ParameterizedTest(name = "[{index}] {0}")
	@DisplayName("Bearer 가 아닌 인증 방식도 401 로 통일한다")
	@CsvSource({"Basic dXNlcjpwYXNz", "Token abc", "Bearer"})
	void rejectsNonBearerAuthorization(String header) throws Exception {
		MockHttpServletRequest request = request("GET", GUARDED);
		request.addHeader(HttpHeaders.AUTHORIZATION, header);
		MockHttpServletResponse response = new MockHttpServletResponse();

		doFilter(request, response, NOW);

		assertError(response, ErrorCode.UNAUTHORIZED);
	}

	@Test
	@DisplayName("다른 키로 서명한 토큰은 401 이다")
	void rejectsForgedToken() throws Exception {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		String forged = Jwts.builder()
				.subject(userId.value())
				.issuedAt(Date.from(NOW))
				.expiration(Date.from(NOW.plus(TTL)))
				.signWith(generator.generateKeyPair().getPrivate(), Jwts.SIG.RS256)
				.compact();

		MockHttpServletRequest request = request("GET", GUARDED);
		request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + forged);
		MockHttpServletResponse response = new MockHttpServletResponse();

		doFilter(request, response, NOW);

		assertError(response, ErrorCode.UNAUTHORIZED);
	}

	@Test
	@DisplayName("만료된 토큰은 재발급을 유도하도록 ACCESS_TOKEN_EXPIRED 로 구분한다")
	void rejectsExpiredTokenWithDistinctCode() throws Exception {
		MockHttpServletRequest request = request("GET", GUARDED);
		request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token(NOW, TTL, userId.value()));
		MockHttpServletResponse response = new MockHttpServletResponse();

		doFilter(request, response, NOW.plus(TTL));

		assertError(response, ErrorCode.ACCESS_TOKEN_EXPIRED);
	}

	@ParameterizedTest(name = "[{index}] {0} {1}")
	@DisplayName("/auth 아래라도 Public 목록에 없으면 인증이 필요하다")
	@CsvSource({
			"POST,/api/v1/auth/logout",
			"POST,/api/v1/auth/identities/link",
			"GET,/api/v1/auth/identities",
			"DELETE,/api/v1/auth/identities/aid_01JAV7K3M2Q8XZPWY4RTBCDEFG",
			"POST,/api/v1/auth/identity-verifications",
			"POST,/api/v1/auth/identity-verifications/iv_01JT3K9M7XKPZ9WY2RTBCDEF/verify"})
	void guardsAuthPathsThatAreNotPublic(String method, String path) throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();

		doFilter(request(method, path), response, NOW);

		assertError(response, ErrorCode.UNAUTHORIZED);
	}

	@Test
	@DisplayName("새 API 버전이 생겨도 열리지 않는다 — /api/ 전체가 경계다")
	void guardsFutureApiVersions() throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();

		doFilter(request("GET", "/api/v2/users/me"), response, NOW);

		assertError(response, ErrorCode.UNAUTHORIZED);
	}

	@Test
	@DisplayName("Public 목록은 Method 까지 본다 — 같은 경로의 다른 Method 는 막는다")
	void publicListMatchesMethodToo() throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();

		doFilter(request("GET", "/api/v1/auth/signup"), response, NOW);

		assertError(response, ErrorCode.UNAUTHORIZED);
	}

	// ─────────────────────────────────────────────────────────

	@SuppressWarnings("unchecked")
	private static void assertError(MockHttpServletResponse response, ErrorCode expected)
			throws Exception {

		assertThat(response.getStatus()).isEqualTo(expected.status().value());
		assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
		assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
		assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
		assertThat(response.getHeader(HttpHeaders.PRAGMA)).isEqualTo("no-cache");

		Map<String, Object> body = MAPPER.readValue(response.getContentAsString(), Map.class);
		assertThat(body.get("code")).isEqualTo(expected.name());
		assertThat(body.get("status")).isEqualTo(expected.status().value());
		assertThat(body.get("message")).isEqualTo(expected.message());
		assertThat(body.get("requestId"))
				.as("문의가 들어오면 이 값으로 로그를 찾는다 (규약 §3)")
				.isEqualTo(REQUEST_ID);
		assertThat(body.get("timestamp")).isNotNull();
		assertThat(body.get("details")).isEqualTo(List.of());
	}

	private static MockHttpServletRequest request(String method, String uri) {
		MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
		// RequestIdFilter 가 앞에서 채워둔 값. 401 본문에도 같은 ID 가 들어가야 한다.
		request.setAttribute(RequestIdFilter.ATTRIBUTE, REQUEST_ID);
		return request;
	}

	private static MockFilterChain doFilter(MockHttpServletRequest request, Instant now)
			throws Exception {
		return doFilter(request, new MockHttpServletResponse(), now);
	}

	private static MockFilterChain doFilter(MockHttpServletRequest request,
			MockHttpServletResponse response, Instant now) throws Exception {

		Clock clock = Clock.fixed(now, ZoneOffset.UTC);
		var filter = new GatewayAuthenticationFilter(
				new GatewayJwtVerifier(keyPair.getPublic(), clock), MAPPER, clock);

		MockFilterChain chain = new MockFilterChain();
		filter.doFilter(request, response, chain);
		return chain;
	}

	private static String token(Instant issuedAt, Duration ttl, String subject) {
		return Jwts.builder()
				.subject(subject)
				.issuedAt(Date.from(issuedAt))
				.expiration(Date.from(issuedAt.plus(ttl)))
				.signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
				.compact();
	}
}
