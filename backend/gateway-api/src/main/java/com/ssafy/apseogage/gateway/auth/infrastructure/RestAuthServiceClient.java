package com.ssafy.apseogage.gateway.auth.infrastructure;

import com.ssafy.apseogage.gateway.auth.application.AuthServiceClient;
import com.ssafy.apseogage.gateway.common.error.BusinessException;
import com.ssafy.apseogage.gateway.common.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class RestAuthServiceClient implements AuthServiceClient {

	private static final Logger log = LoggerFactory.getLogger(RestAuthServiceClient.class);
	private static final Duration TIMEOUT = Duration.ofSeconds(5);
	private static final String INTERNAL_CALLER = "gateway";

	private final RestClient restClient;

	public RestAuthServiceClient(@Value("${apseogage.auth.base-url}") String authBaseUrl) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(TIMEOUT);
		factory.setReadTimeout(TIMEOUT);
		this.restClient = RestClient.builder()
				.baseUrl(authBaseUrl)
				.requestFactory(factory)
				.build();
	}

	@Override
	public AuthResponse signup(UUID idempotencyKey, String requestId, String body) {
		return forward("/internal/auth/signup", idempotencyKey, requestId, body, "회원가입");
	}

	@Override
	public AuthResponse socialLogin(String requestId, String body) {
		return forward("/internal/auth/social/login", null, requestId, body, "소셜 로그인");
	}

	/**
	 * 본문을 그대로 Auth 로 넘기고 상태·Content-Type·본문을 보존한다.
	 *
	 * @param idempotencyKey 없는 계약이면 {@code null}
	 * @param what 로그에 쓸 호출 이름. 실패 로그에 본문을 남기지 않으므로 이것으로 구분한다
	 */
	private AuthResponse forward(
			String uri, UUID idempotencyKey, String requestId, String body, String what) {
		try {
			var spec = restClient.post()
					.uri(uri)
					.contentType(MediaType.APPLICATION_JSON)
					.accept(MediaType.APPLICATION_JSON)
					.header("X-Request-Id", requestId)
					.header("X-Internal-Caller", INTERNAL_CALLER);
			if (idempotencyKey != null) {
				spec = spec.header("Idempotency-Key", idempotencyKey.toString());
			}
			return spec.body(body)
					.exchange((request, response) -> new AuthResponse(
							response.getStatusCode(),
							response.getHeaders().getContentType() == null
									? MediaType.APPLICATION_JSON
									: response.getHeaders().getContentType(),
							new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8)));
		} catch (RestClientException e) {
			log.warn("Auth {} 호출 실패 requestId={}", what, requestId, e);
			throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
		}
	}
}
