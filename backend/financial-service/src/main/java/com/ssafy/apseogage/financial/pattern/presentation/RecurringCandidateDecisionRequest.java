package com.ssafy.apseogage.financial.pattern.presentation;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * {@code REC-02} 요청 본문 ({@code rec.md} §1).
 *
 * <p>{@code status} 만 필수다. 나머지는 {@code PATCH} 의미론대로 <b>보내지 않으면 변경
 * 없음</b>이고, {@code category} 는 {@code MODIFIED} 일 때만 필수다.
 *
 * <p>문자열로 받는 이유: 모르는 enum 값이 오면 Jackson 이 역직렬화 단계에서 터져
 * {@code 400} 이 나가긴 하지만 어느 필드가 문제인지 메시지에 담기지 않는다. 직접 파싱해
 * <i>"후보 상태 값을 확인해 주세요"</i> 를 돌려준다.
 *
 * @param status   {@code CONFIRMED} · {@code MODIFIED} · {@code EXCLUDED}
 * @param category 확정 분류. {@code RecurringCategory} 이름
 * @param amount   확정 금액(원 단위 정수). 실수로 받지 않는다 (FR-NORM-003)
 * @param frequency 주기 보정. <b>이번 범위에서 받지 않는다</b> — 저장할 곳이 없어
 *                  받아두면 조용히 버려진다. 값이 오면 거절한다 (Spec §예외 상황)
 * @param endsAt   반복 종료 예정일
 * @param label    사용자 지정 명칭. 컬럼이 {@code VARCHAR(100)} 이라 넘으면 PostgreSQL 이
 *                 {@code 22001} 로 거절하고 {@code 500} 이 나간다 — 여기서 {@code 400} 으로 막는다
 */
public record RecurringCandidateDecisionRequest(
		String status,
		String category,
		Long amount,
		Object frequency,
		LocalDate endsAt,
		@Size(max = LABEL_MAX_LENGTH, message = "명칭은 " + LABEL_MAX_LENGTH + "자까지 입력할 수 있습니다.")
		String label) {

	/** {@code recurring_pattern.label} 컬럼 길이 (`V3`). */
	public static final int LABEL_MAX_LENGTH = 100;
}
