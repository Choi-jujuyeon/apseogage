package com.ssafy.apseogage.gateway.auth.application;

import java.util.UUID;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;

public interface AuthServiceClient {

	AuthResponse signup(UUID idempotencyKey, String requestId, String body);

	/**
	 * AUTH-04 소셜 로그인.
	 *
	 * <p>{@code Idempotency-Key} 를 받지 않는다. 계약에 없고, 같은 요청을 다시 보내도
	 * 같은 {@code (provider, providerUserId)} 가 같은 사용자로 수렴한다.
	 */
	AuthResponse socialLogin(String requestId, String body);

	record AuthResponse(HttpStatusCode status, MediaType contentType, String body) {
	}
}
