package com.ssafy.apseogage.gateway.auth.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.apseogage.gateway.auth.application.AuthServiceClient;
import com.ssafy.apseogage.gateway.common.error.BusinessException;
import com.ssafy.apseogage.gateway.common.error.ErrorCode;
import com.ssafy.apseogage.gateway.common.error.GlobalExceptionHandler;
import com.ssafy.apseogage.gateway.common.web.RequestIdFilter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AuthGatewayControllerTest {

	private static final UUID KEY =
			UUID.fromString("4e2b8c1a-7f3d-4b21-9c8e-1a2b3c4d5e6f");
	private static final String BODY = "{\"email\":\"owner@example.com\"}";

	private AuthServiceClient client;
	private MockMvc mvc;

	@BeforeEach
	void setUp() {
		client = mock(AuthServiceClient.class);
		mvc = MockMvcBuilders.standaloneSetup(new AuthGatewayController(client))
				.setControllerAdvice(new GlobalExceptionHandler(Clock.fixed(
						Instant.parse("2026-09-10T00:00:00Z"), ZoneOffset.UTC)))
				.addFilters(new RequestIdFilter())
				.build();
	}

	@Test
	void validatesAndForwardsIdempotencyAndRequestHeaders() throws Exception {
		when(client.signup(KEY, "request-123", BODY)).thenReturn(
				new AuthServiceClient.AuthResponse(HttpStatus.CREATED, MediaType.APPLICATION_JSON,
						"{\"accessToken\":\"token\"}"));

		mvc.perform(post("/api/v1/auth/signup")
						.header("Idempotency-Key", KEY)
						.header("X-Request-Id", "request-123")
						.contentType(MediaType.APPLICATION_JSON)
						.content(BODY))
				.andExpect(status().isCreated())
				.andExpect(header().string("X-Request-Id", "request-123"))
				.andExpect(header().string("Cache-Control", "no-store"))
				.andExpect(header().string("Pragma", "no-cache"))
				.andExpect(jsonPath("$.accessToken").value("token"));

		verify(client).signup(KEY, "request-123", BODY);
	}

	@Test
	void preservesReplayStatusFromAuth() throws Exception {
		when(client.signup(any(), any(), any())).thenReturn(
				new AuthServiceClient.AuthResponse(HttpStatus.OK, MediaType.APPLICATION_JSON, "{}"));

		mvc.perform(post("/api/v1/auth/signup")
						.header("Idempotency-Key", KEY)
						.contentType(MediaType.APPLICATION_JSON)
						.content(BODY))
				.andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", "no-store"))
				.andExpect(header().string("Pragma", "no-cache"));
	}

	@Test
	void preservesAuthContractErrorStatusAndBody() throws Exception {
		when(client.signup(any(), any(), any())).thenReturn(
				new AuthServiceClient.AuthResponse(HttpStatus.CONFLICT, MediaType.APPLICATION_JSON,
						"{\"code\":\"IDEMPOTENCY_KEY_REUSED\",\"details\":[]}"));

		mvc.perform(post("/api/v1/auth/signup")
						.header("Idempotency-Key", KEY)
						.contentType(MediaType.APPLICATION_JSON)
						.content(BODY))
				.andExpect(status().isConflict())
				.andExpect(header().string("Cache-Control", "no-store"))
				.andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
	}

	@Test
	void mapsAuthTransportFailureToServiceUnavailable() throws Exception {
		when(client.signup(any(), any(), any()))
				.thenThrow(new BusinessException(ErrorCode.SERVICE_UNAVAILABLE));

		mvc.perform(post("/api/v1/auth/signup")
						.header("Idempotency-Key", KEY)
						.contentType(MediaType.APPLICATION_JSON)
						.content(BODY))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
	}

	@Test
	void rejectsMissingOrMalformedIdempotencyKeyBeforeCallingAuth() throws Exception {
		mvc.perform(post("/api/v1/auth/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content(BODY))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		mvc.perform(post("/api/v1/auth/signup")
						.header("Idempotency-Key", "not-a-uuid")
						.contentType(MediaType.APPLICATION_JSON)
						.content(BODY))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		verify(client, never()).signup(any(), any(), any());
	}

	/**
	 * Gateway 는 본문을 파싱하지 않지만 <b>형식은 계약대로 강제한다.</b>
	 * 이게 없으면 {@code text/plain} 요청도 받아 Auth 에는 JSON 이라고 넘긴다.
	 */
	@Test
	void rejectsNonJsonContentTypeBeforeCallingAuth() throws Exception {
		mvc.perform(post("/api/v1/auth/signup")
						.header("Idempotency-Key", KEY)
						.contentType(MediaType.TEXT_PLAIN)
						.content(BODY))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		verify(client, never()).signup(any(), any(), any());
	}
}
