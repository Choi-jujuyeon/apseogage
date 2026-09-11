package com.ssafy.apseogage.gateway.business.presentation;

import com.ssafy.apseogage.gateway.auth.application.AuthServiceClient;
import com.ssafy.apseogage.gateway.auth.application.PermissionLookup;
import com.ssafy.apseogage.gateway.auth.application.UserPermissions;
import com.ssafy.apseogage.gateway.auth.web.GatewayAuthenticationFilter;
import com.ssafy.apseogage.gateway.common.api.ApiPaths;
import com.ssafy.apseogage.gateway.common.error.BusinessException;
import com.ssafy.apseogage.gateway.common.error.ErrorCode;
import com.ssafy.apseogage.gateway.common.web.RequestIdFilter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 사업장 요청의 Gateway 경계 (BIZ-01~04).
 *
 * <p><b>여기가 Ownership 을 판정하는 자리다</b> (CLAUDE.md §5). JWT 가 준
 * {@code usr_} ID 로 권한을 가져와 (Redis → miss 면 Auth REST) 대상 사업장이 그 목록에
 * 있는지 본다. 없으면 <b>403 이 아니라 404</b> 다 — 403 은 그 사업장의 존재를 알려준다
 * (공통규약 §2).
 *
 * <p>판정 결과는 {@code X-User-Id} 로 내려간다 (§13.2). Auth 는 그 값을 신뢰하되
 * 사업장 접근 권한은 <b>스스로 다시 확인한다</b> — 판정이 두 겹이라 한쪽이 틀려도
 * 남의 사업장이 나가지 않는다.
 *
 * <p>{@link com.ssafy.apseogage.gateway.auth.presentation.AuthGatewayController} 와 같이
 * <b>본문을 파싱하지 않는다.</b> 검증 규칙은 Auth 가 소유한다.
 */
@RestController
@RequestMapping(ApiPaths.V1 + "/businesses")
@Tag(name = "Business", description = "사업장 생성·조회·수정·목록. 인증과 Ownership 판정이 필요하다.")
public class BusinessGatewayController {

	private final AuthServiceClient authServiceClient;
	private final PermissionLookup permissionLookup;

	public BusinessGatewayController(
			AuthServiceClient authServiceClient, PermissionLookup permissionLookup) {
		this.authServiceClient = authServiceClient;
		this.permissionLookup = permissionLookup;
	}

	/** BIZ-01. 아직 사업장이 없을 수 있으므로 Ownership 판정 대상이 아니다. */
	@PostMapping
	public ResponseEntity<String> create(
			@RequestHeader("Idempotency-Key") UUID idempotencyKey,
			@RequestBody String body,
			HttpServletRequest request) {
		return preserve(authServiceClient.createBusiness(
				internalUserId(request), idempotencyKey, requestId(request), body));
	}

	/** BIZ-04. 목록은 사업장을 지목하지 않으므로 사용자 판정만 한다. */
	@GetMapping
	public ResponseEntity<String> list(HttpServletRequest request) {
		return preserve(authServiceClient.listBusinesses(
				internalUserId(request), requestId(request), request.getQueryString()));
	}

	/** BIZ-02. */
	@GetMapping("/{businessId}")
	public ResponseEntity<String> read(
			@PathVariable String businessId, HttpServletRequest request) {
		return preserve(authServiceClient.readBusiness(
				ownedUserId(request, businessId), requestId(request), businessId));
	}

	/** BIZ-03. */
	@PatchMapping("/{businessId}")
	public ResponseEntity<String> update(
			@PathVariable String businessId,
			@RequestHeader(HttpHeaders.IF_MATCH) String ifMatch,
			@RequestBody String body,
			HttpServletRequest request) {
		return preserve(authServiceClient.updateBusiness(
				ownedUserId(request, businessId), requestId(request), businessId, ifMatch, body));
	}

	/**
	 * 그 사업장에 접근할 수 있는지 판정하고 내부 사용자 ID 를 돌려준다.
	 *
	 * <p>권한을 확인하지 못하면 {@link PermissionLookup} 이 fail-closed 로 막는다.
	 */
	private long ownedUserId(HttpServletRequest request, String businessId) {
		UserPermissions permissions = permissions(request);
		if (permissions.access(businessId).isEmpty()) {
			// 없는 사업장과 남의 사업장을 구분하지 않는다.
			throw BusinessException.notFound();
		}
		return requireInternalUserId(permissions);
	}

	/** 사업장을 지목하지 않는 경로용. 사용자만 확인한다. */
	private long internalUserId(HttpServletRequest request) {
		return requireInternalUserId(permissions(request));
	}

	private UserPermissions permissions(HttpServletRequest request) {
		Object userId = request.getAttribute(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE);
		if (userId == null) {
			// 인증 필터를 지났다면 반드시 있다. 없으면 배선이 깨진 것이므로 통과시키지 않는다.
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
		return permissionLookup.of(userId.toString(), requestId(request));
	}

	/**
	 * Auth 가 모르는 사용자면 숫자 ID 가 없다.
	 *
	 * <p>JWT 서명은 유효한데 사용자가 사라진 경우다 (탈퇴 후 Token 이 아직 살아 있음).
	 * {@code X-User-Id} 없이 내려보내면 Auth 가 400 을 주므로 여기서 401 로 끊는다.
	 */
	private static long requireInternalUserId(UserPermissions permissions) {
		if (permissions.internalUserId() == null) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
		return permissions.internalUserId();
	}

	private static String requestId(HttpServletRequest request) {
		return (String) request.getAttribute(RequestIdFilter.ATTRIBUTE);
	}

	/** Auth 의 상태·Content-Type·본문·{@code ETag} 를 그대로 보존한다. */
	private static ResponseEntity<String> preserve(AuthServiceClient.AuthResponse response) {
		ResponseEntity.BodyBuilder builder = ResponseEntity.status(response.status())
				.contentType(response.contentType());
		if (response.etag() != null) {
			builder = builder.eTag(response.etag());
		}
		if (response.location() != null) {
			builder = builder.header(HttpHeaders.LOCATION, response.location());
		}
		return builder.body(response.body());
	}
}
