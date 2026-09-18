package com.ssafy.apseogage.gateway.auth.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.apseogage.gateway.auth.application.AuthServiceClient;
import com.ssafy.apseogage.gateway.auth.application.PermissionLookup;
import com.ssafy.apseogage.gateway.auth.application.UserPermissions;
import com.ssafy.apseogage.gateway.auth.infrastructure.GatewayJwtVerifier;
import com.ssafy.apseogage.gateway.business.presentation.BusinessGatewayController;
import com.ssafy.apseogage.gateway.common.api.PublicId;
import com.ssafy.apseogage.gateway.common.error.GlobalExceptionHandler;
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
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;

/**
 * 로그아웃한 사용자의 Access Token 은 만료 전이어도 통하지 않는다 (FR-AUTH-003 · BE-040-1).
 *
 * <p><b>왜 이 테스트가 따로 있나.</b> Access Token 은 무상태 JWT 라 서명과 만료만으로는
 * 로그아웃을 알 수 없다. 이 방어는 "Auth 가 보낸 {@code sessionsInvalidatedAt} 과 토큰의
 * {@code iat} 를 비교한다" 하나로 서 있고, 그 비교를 지우면 <b>다른 테스트는 전부 그대로
 * 통과한다</b> — 로그아웃 뒤 30분 창이 조용히 열린다.
 *
 * <p>스텁 필터를 쓰지 않고 실제 {@link GatewayAuthenticationFilter} 와 RS256 토큰을 쓴다.
 * 서명이 유효한 진짜 토큰이 거절되는 것을 봐야 의미가 있다.
 */
class LoggedOutTokenRejectionTest {

	private static final Instant NOW = Instant.parse("2026-09-18T00:00:00Z");
	private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

	private static final long INTERNAL_USER_ID = 42L;
	private static final String MINE = "biz_01JAV8Q3M7XKPZ9WY2RTBCDEF";

	private static KeyPair keyPair;
	private static PublicId userId;

	private AuthServiceClient client;
	private PermissionLookup permissionLookup;
	private MockMvc mvc;

	@BeforeAll
	static void setUpKeys() throws Exception {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		keyPair = generator.generateKeyPair();
		userId = PublicId.generate(PublicId.Prefix.USER);
	}

	@BeforeEach
	void setUp() {
		client = mock(AuthServiceClient.class);
		permissionLookup = mock(PermissionLookup.class);
		mvc = MockMvcBuilders
				.standaloneSetup(new BusinessGatewayController(
						client, new GatewayUserContext(permissionLookup)))
				.setControllerAdvice(new GlobalExceptionHandler(CLOCK))
				.addFilters(
						new RequestIdFilter(),
						new GatewayAuthenticationFilter(
								new GatewayJwtVerifier(keyPair.getPublic(), CLOCK),
								new ObjectMapper(), CLOCK))
				.build();
	}

	@Test
	@DisplayName("로그아웃 뒤 발급 시각이 이른 Token 은 만료 전이어도 거절한다")
	void rejectsTokenIssuedBeforeLogout() throws Exception {
		Instant issuedAt = NOW.minus(Duration.ofMinutes(10));
		// 5분 전에 로그아웃했다. 토큰은 그보다 이른 10분 전에 나갔다.
		whenPermissions(NOW.minus(Duration.ofMinutes(5)));

		mvc.perform(get("/api/v1/businesses")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token(issuedAt)))
				.andExpect(status().isUnauthorized())
				// 클라이언트가 재발급 1회를 시도하도록 만료와 같은 코드로 답한다 (공통규약 §8.2).
				.andExpect(jsonPath("$.code").value("ACCESS_TOKEN_EXPIRED"));

		// 거절했으면 내부 서비스로 나가지 않는다.
		verify(client, never()).listBusinesses(anyLong(), any(), any());
	}

	@Test
	@DisplayName("로그아웃 뒤 다시 받은 Token 은 통과한다")
	void acceptsTokenIssuedAfterLogout() throws Exception {
		whenPermissions(NOW.minus(Duration.ofMinutes(10)));
		when(client.listBusinesses(eq(INTERNAL_USER_ID), any(), any())).thenReturn(ok());

		mvc.perform(get("/api/v1/businesses")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token(NOW.minus(Duration.ofMinutes(1)))))
				.andExpect(status().isOk());
	}

	/**
	 * {@code iat} 는 초 단위로 잘려 나간다. 무효화와 같은 초에 재로그인한 사용자가 튕기면
	 * 로그아웃 직후 로그인이 안 되는 것처럼 보인다.
	 */
	@Test
	@DisplayName("무효화와 같은 초에 발급된 Token 은 통과한다")
	void acceptsTokenIssuedInTheSameSecond() throws Exception {
		whenPermissions(NOW.minus(Duration.ofMinutes(5)).plusMillis(400));
		when(client.listBusinesses(eq(INTERNAL_USER_ID), any(), any())).thenReturn(ok());

		mvc.perform(get("/api/v1/businesses")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token(NOW.minus(Duration.ofMinutes(5)))))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("무효화한 적이 없으면 언제 발급됐든 통과한다")
	void acceptsWhenNeverInvalidated() throws Exception {
		whenPermissions(null);
		when(client.listBusinesses(eq(INTERNAL_USER_ID), any(), any())).thenReturn(ok());

		mvc.perform(get("/api/v1/businesses")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token(NOW.minus(Duration.ofMinutes(29)))))
				.andExpect(status().isOk());
	}

	/**
	 * 무효화 이력이 있는데 발급 시각을 모르면 통과시키지 않는다.
	 *
	 * <p>검사를 "iat 가 있을 때만" 으로 느슨하게 바꾸면 이 테스트가 깨진다 — 그 변경은
	 * 인증 필터 배선이 어긋난 순간 로그아웃 방어를 조용히 끄는 것과 같다.
	 */
	@Test
	@DisplayName("발급 시각을 알 수 없는데 무효화 이력이 있으면 fail-closed 로 거절한다")
	void rejectsWhenIssuedAtMissingButInvalidationExists() {
		UserPermissions permissions = new UserPermissions(
				userId.value(), INTERNAL_USER_ID, NOW.minus(Duration.ofMinutes(5)), List.of());
		PermissionLookup lookup = mock(PermissionLookup.class);
		when(lookup.of(eq(userId.value()), any())).thenReturn(permissions);

		var request = new org.springframework.mock.web.MockHttpServletRequest();
		request.setAttribute(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE, userId);
		// ISSUED_AT_ATTRIBUTE 를 일부러 넣지 않는다.

		org.assertj.core.api.Assertions
				.assertThatThrownBy(() -> new GatewayUserContext(lookup).permissions(request))
				.isInstanceOf(com.ssafy.apseogage.gateway.common.error.BusinessException.class);
	}

	private void whenPermissions(Instant sessionsInvalidatedAt) {
		when(permissionLookup.of(eq(userId.value()), any())).thenReturn(new UserPermissions(
				userId.value(), INTERNAL_USER_ID, sessionsInvalidatedAt,
				List.of(new UserPermissions.BusinessAccess(
						MINE, "로컬카페", "OWNER", null, List.of(), 3_000_000L))));
	}

	private static AuthServiceClient.AuthResponse ok() {
		return AuthServiceClient.AuthResponse.of(
				HttpStatus.OK, MediaType.APPLICATION_JSON, "{\"content\":[]}");
	}

	private static String token(Instant issuedAt) {
		return Jwts.builder()
				.subject(userId.value())
				.claim("iv", true)
				.issuedAt(Date.from(issuedAt))
				.expiration(Date.from(issuedAt.plus(Duration.ofMinutes(30))))
				.signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
				.compact();
	}
}
