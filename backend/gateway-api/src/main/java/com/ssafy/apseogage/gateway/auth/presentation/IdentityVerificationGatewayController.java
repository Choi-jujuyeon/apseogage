package com.ssafy.apseogage.gateway.auth.presentation;

import com.ssafy.apseogage.gateway.auth.application.AuthServiceClient;
import com.ssafy.apseogage.gateway.auth.web.GatewayUserContext;
import com.ssafy.apseogage.gateway.common.api.ApiPaths;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 본인인증 요청의 Gateway 경계 (AUTH-08 · AUTH-09).
 *
 * <p>{@link AuthGatewayController} 와 나눈 이유는 <b>인증이 필요하기 때문</b>이다. 저쪽은
 * 공개 엔드포인트만 모아두었고 여기는 로그인한 사용자만 부른다 —
 * {@code GatewayAuthenticationFilter} 의 allowlist 에 넣지 않으므로 기본값대로 막힌다.
 *
 * <p>사업장을 지목하지 않으므로 Ownership 판정은 하지 않고 사용자만 확인한다.
 * 본인인증은 계정 단위이지 사업장 단위가 아니다.
 *
 * <p>다른 Gateway Controller 와 같이 <b>본문을 파싱하지 않는다.</b> 검증 규칙은 Auth 가
 * 소유한다.
 */
@RestController
@RequestMapping(ApiPaths.V1 + "/auth/identity-verifications")
@Tag(name = "Identity Verification",
		description = "PortOne V2 본인인증 시작·서버 검증. 로그인한 사용자만 호출한다.")
public class IdentityVerificationGatewayController {

	private final AuthServiceClient authServiceClient;
	private final GatewayUserContext userContext;

	public IdentityVerificationGatewayController(
			AuthServiceClient authServiceClient, GatewayUserContext userContext) {
		this.authServiceClient = authServiceClient;
		this.userContext = userContext;
	}

	/** AUTH-08. 최초 발급은 {@code 201}, 같은 {@code Idempotency-Key} 재요청은 {@code 200}. */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<String> start(
			@RequestHeader("Idempotency-Key") UUID idempotencyKey,
			@RequestBody String body,
			HttpServletRequest request) {
		return preserve(authServiceClient.startIdentityVerification(
				userContext.internalUserId(request),
				idempotencyKey,
				GatewayUserContext.requestId(request),
				body));
	}

	/** AUTH-09. 연결 가능한 계정이 없어도 {@code 200} 이다. */
	@PostMapping("/{identityVerificationId}/verify")
	public ResponseEntity<String> verify(
			@PathVariable String identityVerificationId, HttpServletRequest request) {
		return preserve(authServiceClient.verifyIdentityVerification(
				userContext.internalUserId(request),
				GatewayUserContext.requestId(request),
				identityVerificationId));
	}

	/**
	 * Auth 의 상태·Content-Type·본문·{@code Location} 을 그대로 보존한다.
	 *
	 * <p>본인 확인 결과가 든 응답이라 브라우저·중간 캐시에 남지 않게 막는다 (공통규약 §2).
	 */
	private static ResponseEntity<String> preserve(AuthServiceClient.AuthResponse response) {
		ResponseEntity.BodyBuilder builder = ResponseEntity.status(response.status())
				.contentType(response.contentType())
				.cacheControl(CacheControl.noStore())
				.header(HttpHeaders.PRAGMA, "no-cache");
		if (response.location() != null) {
			// 자원 URI 를 아는 쪽은 Auth 다. Gateway 가 합성하지 않는다.
			builder = builder.header(HttpHeaders.LOCATION, response.location());
		}
		return builder.body(response.body());
	}
}
