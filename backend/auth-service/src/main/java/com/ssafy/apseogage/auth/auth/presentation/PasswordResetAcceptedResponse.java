package com.ssafy.apseogage.auth.auth.presentation;

/**
 * 재설정 메일 요청 접수 응답 (AUTH-13).
 *
 * <p><b>계정이 있든 없든 완전히 같은 값을 돌려준다.</b> 차이가 드러나면 가입된 이메일을
 * 찾는 수단이 된다. 그래서 {@code accepted} 는 상수 {@code true} 다 — 발송 성공 여부가
 * 아니라 "접수했다"는 뜻이다.
 */
public record PasswordResetAcceptedResponse(boolean accepted, String message) {

	private static final String SAME_MESSAGE = "계정이 존재하면 재설정 안내를 발송했습니다.";

	public static PasswordResetAcceptedResponse alwaysSame() {
		return new PasswordResetAcceptedResponse(true, SAME_MESSAGE);
	}
}
