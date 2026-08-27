package com.ssafy.apseogage.edge.common.error;

import java.util.List;

/**
 * 전 서비스 공통 에러 응답.
 *
 * <p>message 는 사용자에게 그대로 보여줄 문장이다.
 * 스택 트레이스 · SQL · 내부 경로를 넣지 않는다.
 * requestId 는 로그 추적용으로 항상 포함한다 (NFR-024).
 */
public record ErrorResponse(
		String code,
		String message,
		String requestId,
		List<FieldError> fieldErrors) {

	public record FieldError(String field, String reason) {
	}

	public static ErrorResponse of(String code, String message, String requestId) {
		return new ErrorResponse(code, message, requestId, List.of());
	}
}
