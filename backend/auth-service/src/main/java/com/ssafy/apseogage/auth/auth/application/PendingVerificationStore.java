package com.ssafy.apseogage.auth.auth.application;

import java.time.Instant;
import java.util.Optional;

/**
 * 진행 중인 본인인증 기록 (AUTH-08 → AUTH-09 사이).
 *
 * <p><b>DB 가 아닌 이유</b>는 {@code core.user_identity.identity_hash} 가
 * {@code NOT NULL} 인데 이 단계에는 CI 가 없기 때문이다. 빈 값으로 채우면 CI 로 계정을
 * 찾는 질의가 "CI 없는 행들"을 같은 사람으로 묶는다 — 이 기능이 막아야 할 사고다.
 * 수명도 10분이라 TTL 이 맞는 자리다
 * (Spec 2026-09-11-portone-identity-verification §핵심 설계).
 *
 * <p><b>fail-closed 다.</b> 저장·조회가 실패하면 검증을 진행하지 않는다. 권한 캐시와 달리
 * 여기는 캐시가 아니라 <b>유일한 기록</b>이라 DB 에 정답이 없다.
 */
public interface PendingVerificationStore {

	/**
	 * 발급 기록을 남긴다. TTL 은 {@code expiresAt} 까지다.
	 *
	 * @throws com.ssafy.apseogage.auth.common.error.BusinessException
	 *     저장하지 못하면 {@code SERVICE_UNAVAILABLE}
	 */
	void save(Pending pending);

	Optional<Pending> find(String identityVerificationId);

	/**
	 * 같은 사용자의 같은 {@code Idempotency-Key} 가 이미 발급한 식별자를 찾는다.
	 *
	 * <p>키를 사용자별로 나눈다. 전역으로 두면 남이 고른 UUID 와 겹쳤을 때 그 사람의
	 * 인증 식별자를 돌려받는다.
	 */
	Optional<String> findByIdempotencyKey(long userId, String idempotencyKey);

	void rememberIdempotencyKey(long userId, String idempotencyKey, String identityVerificationId);

	/**
	 * @param userId 발급을 요청한 내부 사용자 ID. 검증 때 호출자와 같은지 확인한다
	 * @param purpose {@code ACCOUNT_LINK} 또는 {@code IDENTITY_CONFIRM}
	 * @param expiresAt 인증 요청 만료 시각 (발급 후 10분)
	 */
	record Pending(String identityVerificationId, long userId, String purpose, Instant expiresAt) {
	}
}
