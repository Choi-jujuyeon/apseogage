package com.ssafy.apseogage.gateway.auth.presentation;

import com.ssafy.apseogage.gateway.auth.application.AuthServiceClient;
import com.ssafy.apseogage.gateway.common.api.ApiPaths;
import com.ssafy.apseogage.gateway.common.web.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 외부 인증 요청을 private Auth Service 계약으로 전달하는 Gateway 경계. */
@RestController
@RequestMapping(ApiPaths.V1 + "/auth")
public class AuthGatewayController {

	private final AuthServiceClient authServiceClient;

	public AuthGatewayController(AuthServiceClient authServiceClient) {
		this.authServiceClient = authServiceClient;
	}

	@PostMapping("/signup")
	public ResponseEntity<String> signup(
			@RequestHeader("Idempotency-Key") UUID idempotencyKey,
			@RequestBody String body,
			HttpServletRequest request) {
		String requestId = (String) request.getAttribute(RequestIdFilter.ATTRIBUTE);
		var response = authServiceClient.signup(idempotencyKey, requestId, body);
		return ResponseEntity.status(response.status())
				.contentType(response.contentType())
				.body(response.body());
	}
}
