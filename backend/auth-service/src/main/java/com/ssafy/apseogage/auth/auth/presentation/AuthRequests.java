package com.ssafy.apseogage.auth.auth.presentation;

import jakarta.validation.constraints.NotBlank;

/**
 * Auth Internal REST 의 요청 본문들.
 *
 * <p>한 파일에 모은 이유: 전부 필드 한두 개짜리 껍데기이고 같은 계약(AUTH-02·03·05·07·13·14)에
 * 속한다. 파일 여섯 개로 흩으면 계약이 바뀔 때 어디를 함께 고쳐야 하는지가 안 보인다.
 *
 * <p><b>형식 검증만 여기서 한다.</b> 비밀번호 정책·이메일 정규화 같은 규칙은 Domain 이
 * 갖는다 — {@code @NotBlank} 로 막으면 오류 상세가 계약과 달라지고 규칙이 두 곳에 생긴다.
 */
public final class AuthRequests {

	private AuthRequests() {
	}

	/** AUTH-02 회원가입. */
	public record Signup(
			String email,
			String password,
			String nickname,
			boolean termsAgreed) {
	}

	/** AUTH-03 로그인. */
	public record Login(String email, String password) {
	}

	/** AUTH-05 토큰 재발급 · AUTH-07 로그아웃. */
	public record RefreshTokenBody(@NotBlank String refreshToken) {
	}

	/** AUTH-13 재설정 메일 요청. */
	public record PasswordResetRequest(String email) {
	}

	/** AUTH-14 재설정 확정. */
	public record PasswordResetConfirm(@NotBlank String token, String newPassword) {
	}
}
