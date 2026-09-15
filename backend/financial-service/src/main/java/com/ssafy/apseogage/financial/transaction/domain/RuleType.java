package com.ssafy.apseogage.financial.transaction.domain;

/**
 * 규칙을 만든 주체 — 계약의 {@code createdBy} 다 ({@code USER_INPUT | MERCHANT_RULE}).
 *
 * <p>기존 {@code classification_rule.rule_type} 컬럼에 담는다. 이름이 다르므로 주의한다 —
 * {@code created_by_user_id} 는 <b>사람</b>을 가리키는 별 컬럼이며 {@code createdBy} 가 아니다.
 *
 * <p><b>컬럼의 값 집합은 계약보다 넓다.</b> V1 주석은 {@code MERCHANT / DESCRIPTION / AMOUNT_RANGE}
 * 를 정했고 {@code TX-02} 가 {@code USER_INPUT} 을 더했다. 계약은 두 값뿐이므로 읽을 때 접는다 —
 * 사용자 결정은 {@code USER_INPUT} 하나이고 그 밖은 전부 시스템 규칙이다. {@code valueOf} 로 읽으면
 * V1 행에서 500 이 난다 (3차 코드 리뷰). 값을 바꿔 저장하지는 않는다 (BR-013).
 */
public enum RuleType {

	/** 사용자가 만든 규칙. 되돌릴 수 있다. */
	USER_INPUT,

	/**
	 * 시스템 규칙 — 내장 사전, 그리고 V1 의 {@code MERCHANT / DESCRIPTION / AMOUNT_RANGE}.
	 * 되돌릴 사용자 결정이 없으므로 {@code 409} 다.
	 */
	MERCHANT_RULE;

	/** 컬럼 값을 읽는다. {@code USER_INPUT} 만 사용자 결정이고 나머지는 전부 시스템 규칙이다. */
	public static RuleType fromColumn(String raw) {
		return USER_INPUT.name().equals(raw) ? USER_INPUT : MERCHANT_RULE;
	}
}
