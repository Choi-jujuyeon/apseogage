package com.ssafy.apseogage.financial.transaction.presentation;

import jakarta.validation.constraints.Size;

/**
 * {@code TX-02} 요청.
 *
 * <p>{@code category} 와 {@code excluded} 는 <b>다른 축</b>이다. 제외한 거래도 분류를 가질 수
 * 있고 분류를 고쳤다고 제외가 풀리지 않는다 — 그래서 둘 중 최소 하나만 필수다.
 *
 * <p>거래 목록을 받지 않는다. {@code SAME_MERCHANT} 의 대상은 서버가 정한다
 * (Spec §핵심 설계 1).
 *
 * @param scopeToken {@code TX-05} 가 내려준 값. 상태 비교 토큰이며 일회용이 아니다 —
 *                   바꿀 것이 없던 요청 뒤에는 같은 토큰이 다시 통한다
 * @param memo       사용자가 쓴 글. 자르지 않고 상한을 넘으면 거부한다
 */
public record TransactionClassificationRequest(
		String category,
		Boolean excluded,
		String excludeReason,
		String applyScope,
		String scopeToken,
		@Size(max = 200, message = "메모는 200자까지 입력할 수 있어요.") String memo) {
}
