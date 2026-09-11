package com.ssafy.apseogage.financial.datasource.application;

import com.ssafy.apseogage.financial.datasource.domain.VerificationMethod;
import com.ssafy.apseogage.financial.datasource.domain.VerificationState;
import java.time.Instant;

/**
 * DS-07 응답.
 *
 * @param created {@code true} 면 {@code 201}, {@code false} 면 {@code 200} 이다.
 *        계약이 "동일 멱등 요청 또는 같은 범위의 유효한 {@code PENDING} 요청은 새 확인
 *        요청을 만들지 않고 기존 결과를 {@code 200} 으로 반환한다" 를 요구하는데,
 *        <b>두 경우의 본문이 같아서</b> 상태 코드만으로 갈린다. 그 갈림을 문자열이 아니라
 *        boolean 으로 들고 다녀야 컨트롤러가 판단을 다시 하지 않는다
 * @param challengeHint 인증값 자체는 들어가지 않는다. 우리는 그 값을 알지도 못한다
 * @param expiresAt <b>코드 입력 시한</b>이다. 검증에 성공하면 연결 완료 시한으로 다시 쓰이고
 *        DS-08 이 그것을 {@code usableUntil} 로 낸다
 */
public record VerificationStartView(
		String verificationId,
		VerificationState status,
		VerificationMethod verificationMethod,
		String bankName,
		String accountNumberMasked,
		String challengeHint,
		int attemptsRemaining,
		Instant expiresAt,
		Instant createdAt,
		boolean created) {
}
