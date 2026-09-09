package com.ssafy.apseogage.auth.auth.application;

import com.ssafy.apseogage.auth.common.api.PublicId;

/** Refresh Token 저장 계약이 확정되기 전까지의 내부 인증 결과다. */
public record LocalAuthentication(
		String accessToken,
		PublicId userId,
		String email,
		String nickname) {
}
