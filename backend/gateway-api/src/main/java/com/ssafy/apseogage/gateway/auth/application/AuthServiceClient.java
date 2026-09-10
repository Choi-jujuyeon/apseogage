package com.ssafy.apseogage.gateway.auth.application;

import java.util.UUID;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;

public interface AuthServiceClient {

	AuthResponse signup(UUID idempotencyKey, String requestId, String body);

	record AuthResponse(HttpStatusCode status, MediaType contentType, String body) {
	}
}
