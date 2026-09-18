package com.ssafy.apseogage.gateway.auth.web;

import com.ssafy.apseogage.gateway.auth.application.PermissionLookup;
import com.ssafy.apseogage.gateway.auth.application.UserPermissions;
import com.ssafy.apseogage.gateway.common.error.BusinessException;
import com.ssafy.apseogage.gateway.common.error.ErrorCode;
import com.ssafy.apseogage.gateway.common.web.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * 인증된 요청에서 Auth 로 넘길 사용자 문맥을 뽑는다 (공통규약 §13.2).
 *
 * <p>{@link GatewayAuthenticationFilter} 가 남긴 {@code usr_} 공개 ID 로 권한을 조회해
 * <b>내부 숫자 ID</b> 를 얻는다. Gateway 는 DB 가 없어 이 변환을 스스로 못 한다.
 *
 * <p><b>Controller 마다 복사하지 않는다.</b> 한쪽만 {@link #requireInternalUserId} 의
 * {@code null} 검사를 빠뜨리면 {@code X-User-Id} 없이 Auth 로 내려가 계약에 없는
 * {@code 400} 이 난다. 사업장 Ownership 판정처럼 경로마다 다른 규칙은 그 Controller 가 갖고,
 * 모든 인증 경로가 똑같이 하는 이 부분만 여기 모은다.
 */
@Component
public class GatewayUserContext {

	private final PermissionLookup permissionLookup;

	public GatewayUserContext(PermissionLookup permissionLookup) {
		this.permissionLookup = permissionLookup;
	}

	/** 사업장을 지목하지 않는 인증 경로용. 사용자만 확인한다. */
	public long internalUserId(HttpServletRequest request) {
		return requireInternalUserId(permissions(request));
	}

	/**
	 * 권한을 확인하지 못하면 {@link PermissionLookup} 이 fail-closed 로 막는다.
	 *
	 * <p><b>로그아웃된 Access Token 을 여기서 끊는다</b> (FR-AUTH-003). Access Token 은
	 * 무상태 JWT 라 서명만으로는 로그아웃을 알 수 없다. Auth 가 권한과 함께 보내는
	 * {@code sessionsInvalidatedAt} 과 토큰의 {@code iat} 를 비교한다 — 폐기 목록을 따로
	 * 두지 않아 <b>Redis 왕복이 늘지 않는다.</b> 이 메서드가 모든 인증 경로의 관문이라
	 * 사업장 API 든 {@code /auth/**} 든 같은 판정을 받는다.
	 */
	public UserPermissions permissions(HttpServletRequest request) {
		Object userId = request.getAttribute(GatewayAuthenticationFilter.USER_ID_ATTRIBUTE);
		if (userId == null) {
			// 인증 필터를 지났다면 반드시 있다. 없으면 배선이 깨진 것이므로 통과시키지 않는다.
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
		UserPermissions permissions = permissionLookup.of(userId.toString(), requestId(request));
		requireIssuedAfterInvalidation(request, permissions);
		return permissions;
	}

	/**
	 * 만료가 아니라 폐기지만 {@code ACCESS_TOKEN_EXPIRED} 로 답한다.
	 *
	 * <p>클라이언트가 해야 할 일이 같기 때문이다 — 재발급 1회 (공통규약 §8.2). 정말
	 * 로그아웃한 사용자는 Refresh Token 도 끊겨 있어 재발급이 실패하고 로그인으로 간다.
	 * 다른 기기에서 로그아웃당한 사용자는 재발급이 성공해 그대로 이어 쓴다.
	 * 새 코드를 만들면 프론트가 같은 처리를 하는 분기를 하나 더 갖게 된다.
	 */
	private static void requireIssuedAfterInvalidation(
			HttpServletRequest request, UserPermissions permissions) {
		if (permissions.sessionsInvalidatedAt() == null) {
			// 무효화한 적이 없는 사용자다. 비교할 기준이 없으니 iat 도 필요 없다.
			return;
		}
		Object issuedAt = request.getAttribute(GatewayAuthenticationFilter.ISSUED_AT_ATTRIBUTE);
		// 여기까지 왔으면 끊어야 할 토큰이 있다는 뜻이다. 발급 시각을 모르면 통과시키지 않는다.
		if (!(issuedAt instanceof Instant iat)) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
		if (!permissions.issuedTokenStillValid(iat)) {
			throw new BusinessException(ErrorCode.ACCESS_TOKEN_EXPIRED);
		}
	}

	/**
	 * Auth 가 모르는 사용자면 숫자 ID 가 없다.
	 *
	 * <p>JWT 서명은 유효한데 사용자가 사라진 경우다 (탈퇴 후 Token 이 아직 살아 있음).
	 * {@code X-User-Id} 없이 내려보내면 Auth 가 400 을 주므로 여기서 401 로 끊는다.
	 */
	public static long requireInternalUserId(UserPermissions permissions) {
		if (permissions.internalUserId() == null) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
		return permissions.internalUserId();
	}

	public static String requestId(HttpServletRequest request) {
		return (String) request.getAttribute(RequestIdFilter.ATTRIBUTE);
	}
}
