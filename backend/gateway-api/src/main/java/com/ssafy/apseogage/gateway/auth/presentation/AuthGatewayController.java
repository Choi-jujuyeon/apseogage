package com.ssafy.apseogage.gateway.auth.presentation;

import com.ssafy.apseogage.gateway.auth.application.AuthServiceClient;
import com.ssafy.apseogage.gateway.common.api.ApiPaths;
import com.ssafy.apseogage.gateway.common.error.ErrorResponse;
import com.ssafy.apseogage.gateway.common.web.RequestIdFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 외부 인증 요청을 private Auth Service 계약으로 전달하는 Gateway 경계.
 *
 * <p><b>본문을 파싱하지 않는다.</b> 문자열 그대로 넘기고 Auth 의 상태·본문을 보존한다.
 * Gateway 가 같은 검증 규칙을 한 번 더 들고 있으면 두 곳이 어긋날 때
 * 오류 상세가 계약과 달라지고, 규칙이 두 군데 생긴다.
 *
 * <p><b>그래서 명세는 손으로 붙인다.</b> 전달만 하는 핸들러의 시그니처는
 * {@code String → String} 이라 springdoc 이 그대로 적으면 프론트 타입에
 * "본문은 문자열"이 박힌다. 실제 계약은 {@link SignupRequest}·{@link SignupResponse} 이고,
 * 이 클래스의 {@code @ApiResponses} 가 그것을 명세에 적는다.
 */
@RestController
@RequestMapping(ApiPaths.V1 + "/auth")
@Tag(name = "Auth", description = "회원가입·로그인. 인증이 필요 없는 공개 엔드포인트다 (공통규약 §2).")
public class AuthGatewayController {

	private final AuthServiceClient authServiceClient;

	public AuthGatewayController(AuthServiceClient authServiceClient) {
		this.authServiceClient = authServiceClient;
	}

	@Operation(summary = "이메일 회원가입 (AUTH-02)", description = """
			서비스 자체 이메일·비밀번호로 가입한다. 인증이 필요 없다.

			Gateway 는 `Idempotency-Key` 가 UUID 인지만 확인하고 본문은 그대로 Auth 로 넘긴다.
			내부 호출에 `X-Request-Id` 와 `X-Internal-Caller: gateway` 를 붙인다 (공통규약 §13.2).

			같은 `Idempotency-Key` 로 다시 요청하면 새 계정을 만들지 않고 `200` 으로 기존 세션을
			돌려준다. 최초 성공은 `201` 이다.""")
	@ApiResponses({
			@ApiResponse(responseCode = "201", description = "회원가입 성공",
					content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
							schema = @Schema(implementation = SignupResponse.class))),
			@ApiResponse(responseCode = "200",
					description = "같은 Idempotency-Key 재요청. 새 계정을 만들지 않고 기존 세션을 반환한다",
					content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
							schema = @Schema(implementation = SignupResponse.class))),
			@ApiResponse(responseCode = "400",
					description = "VALIDATION_ERROR — Idempotency-Key 누락·형식 오류, "
							+ "이메일 형식 오류, 비밀번호 정책 위반 (details 에 위반 규칙)",
					content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
							schema = @Schema(implementation = ErrorResponse.class))),
			@ApiResponse(responseCode = "409",
					description = "EMAIL_ALREADY_EXISTS — 기존 로그인·계정 연결 안내, "
							+ "IDEMPOTENCY_KEY_REUSED — 같은 키로 다른 본문을 보냈거나 "
							+ "이전 가입 상태가 변경됨",
					content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
							schema = @Schema(implementation = ErrorResponse.class))),
			@ApiResponse(responseCode = "503",
					description = "SERVICE_UNAVAILABLE — Auth Service 호출 실패. 재시도할 수 있다",
					content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
							schema = @Schema(implementation = ErrorResponse.class)))})
	@PostMapping(value = "/signup", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<String> signup(
			@Parameter(description = "중복 실행 방지 키 (UUID)", required = true,
					example = "4e2b8c1a-7f3d-4b21-9c8e-1a2b3c4d5e6f")
			@RequestHeader("Idempotency-Key") UUID idempotencyKey,
			@io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
					content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
							schema = @Schema(implementation = SignupRequest.class)))
			@RequestBody String body,
			HttpServletRequest request) {
		String requestId = (String) request.getAttribute(RequestIdFilter.ATTRIBUTE);
		return preserve(authServiceClient.signup(idempotencyKey, requestId, body));
	}

	@Operation(summary = "소셜 로그인 (AUTH-04)", description = """
			토스·카카오 인가 코드로 서비스 토큰을 발급한다. 인증이 필요 없다.

			처음 로그인하는 제공자 계정이면 새 사용자를 만들고 `isNewUser` 가 `true` 다.
			이미 연결된 수단이면 같은 `user.userId` 를 돌려준다 (FR-AUTH-008).

			**이메일이 같아도 기존 계정에 자동 병합하지 않는다.** 합치려면 본인인증·CI 확인을
			거친다 (AUTH-08 ~ AUTH-10).""")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "토큰 발급 성공",
					content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
							schema = @Schema(implementation = SocialLoginResponse.class))),
			@ApiResponse(responseCode = "400",
					description = "VALIDATION_ERROR — 미지원 provider, 필수값 누락",
					content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
							schema = @Schema(implementation = ErrorResponse.class))),
			@ApiResponse(responseCode = "401",
					description = "SOCIAL_AUTH_FAILED — 인가 코드 만료·위조",
					content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
							schema = @Schema(implementation = ErrorResponse.class))),
			@ApiResponse(responseCode = "502",
					description = "SOCIAL_PROVIDER_UNAVAILABLE — 제공자 장애. "
							+ "내부 세션을 만들지 않는다. 다른 로그인 방식 또는 재시도 안내",
					content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
							schema = @Schema(implementation = ErrorResponse.class))),
			@ApiResponse(responseCode = "503",
					description = "SERVICE_UNAVAILABLE — Auth Service 호출 실패. 재시도할 수 있다",
					content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
							schema = @Schema(implementation = ErrorResponse.class)))})
	@PostMapping(value = "/social/login", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<String> socialLogin(
			@io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
					content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
							schema = @Schema(implementation = SocialLoginRequest.class)))
			@RequestBody String body,
			HttpServletRequest request) {
		String requestId = (String) request.getAttribute(RequestIdFilter.ATTRIBUTE);
		return preserve(authServiceClient.socialLogin(requestId, body));
	}

	/**
	 * Auth 의 상태·Content-Type·본문을 그대로 보존한다.
	 *
	 * <p>Token 이 든 응답이라 브라우저·중간 캐시에 남지 않게 막는다 (공통규약 §2).
	 */
	private static ResponseEntity<String> preserve(AuthServiceClient.AuthResponse response) {
		return ResponseEntity.status(response.status())
				.contentType(response.contentType())
				.cacheControl(CacheControl.noStore())
				.header(HttpHeaders.PRAGMA, "no-cache")
				.body(response.body());
	}
}
