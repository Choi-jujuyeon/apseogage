package com.ssafy.apseogage.financial.datasource.presentation;

import com.ssafy.apseogage.financial.datasource.application.VerificationStartView;
import java.time.OffsetDateTime;

/**
 * DS-07 응답.
 *
 * <p>{@code 201} 과 {@code 200}(복원)의 <b>본문이 같다.</b> 계약이 두 경우에 같은 구조를
 * 요구하므로 응답 타입을 나누지 않고 상태 코드만 컨트롤러가 고른다.
 *
 * <p>인증값은 어디에도 없다. {@code challengeHint} 는 "무엇을 할지" 만 말하고,
 * 애초에 우리가 그 값을 알지도 못한다 (NFR-008).
 */
public record VerificationStartResponse(
		String verificationId,
		String status,
		String verificationMethod,
		String bankName,
		String accountNumberMasked,
		String challengeHint,
		int attemptsRemaining,
		OffsetDateTime expiresAt,
		OffsetDateTime createdAt) {

	public static VerificationStartResponse of(VerificationStartView view) {
		return new VerificationStartResponse(
				view.verificationId(),
				view.status().name(),
				view.verificationMethod().name(),
				view.bankName(),
				view.accountNumberMasked(),
				view.challengeHint(),
				view.attemptsRemaining(),
				DataSourceResponse.offset(view.expiresAt()),
				DataSourceResponse.offset(view.createdAt()));
	}
}
