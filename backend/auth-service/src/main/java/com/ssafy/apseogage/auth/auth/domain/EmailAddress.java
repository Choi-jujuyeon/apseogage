package com.ssafy.apseogage.auth.auth.domain;

import com.ssafy.apseogage.auth.common.error.BusinessException;
import com.ssafy.apseogage.auth.common.error.ErrorCode;
import com.ssafy.apseogage.auth.common.error.ErrorResponse;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * LOCAL 계정 이메일의 정규화·형식 규칙.
 *
 * <p>가입·중복 확인·로그인·비밀번호 재설정이 <b>같은 규칙</b>을 써야 한다.
 * 한 곳만 소문자 변환을 빠뜨리면 {@code Owner@x.com} 으로 가입한 계정을
 * {@code owner@x.com} 으로는 못 찾는데, 중복 확인은 통과해 계정이 두 개가 된다.
 */
public final class EmailAddress {

	private static final Pattern PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

	/** DDL 의 {@code auth_identity.provider_user_id VARCHAR(255)} 와 맞춘다. */
	private static final int MAX_LENGTH = 255;

	private EmailAddress() {
	}

	/** 정규화한 값을 준다. 형식이 틀리면 {@code null} — 계정 조회에서 "없음"으로 이어진다. */
	public static String normalizeOrNull(String email) {
		if (email == null) {
			return null;
		}
		String normalized = email.trim().toLowerCase(Locale.ROOT);
		return normalized.length() <= MAX_LENGTH && PATTERN.matcher(normalized).matches()
				? normalized : null;
	}

	/** 정규화한 값을 주고, 형식이 틀리면 거부한다. 입력 원문은 오류 상세에 넣지 않는다. */
	public static String require(String email) {
		String normalized = normalizeOrNull(email);
		if (normalized == null) {
			throw new BusinessException(
					ErrorCode.VALIDATION_ERROR,
					List.of(ErrorResponse.FieldError.of("email", "이메일 형식이 올바르지 않습니다.")));
		}
		return normalized;
	}
}
