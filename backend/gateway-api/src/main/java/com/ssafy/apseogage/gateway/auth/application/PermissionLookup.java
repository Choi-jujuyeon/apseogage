package com.ssafy.apseogage.gateway.auth.application;

/**
 * Ownership 판정에 쓸 권한을 가져온다 (CLAUDE.md §5 · NFR-011).
 *
 * <p>순서는 <b>Redis 캐시 → miss 면 Auth Internal REST</b> 다.
 * <b>DB 로 fallback 하지 않는다</b> — Gateway 는 DB 커넥션을 갖지 않는다.
 *
 * <p>Redis 와 Auth 가 모두 실패하면 <b>fail-closed</b> 다. 권한을 확인하지 못한 요청을
 * 통과시키지 않는다.
 */
public interface PermissionLookup {

	/**
	 * @throws com.ssafy.apseogage.gateway.common.error.BusinessException
	 *     권한을 확인할 수 없으면 {@code SERVICE_UNAVAILABLE} (fail-closed)
	 */
	UserPermissions of(String userPublicId);
}
