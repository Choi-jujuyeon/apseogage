package com.ssafy.apseogage.financial.transaction.domain;

/**
 * 규칙을 만든 주체 — 계약의 {@code createdBy} 다.
 *
 * <p>기존 {@code classification_rule.rule_type} 컬럼에 담는다. 이름이 다르므로 주의한다 —
 * {@code created_by_user_id} 는 <b>사람</b>을 가리키는 별 컬럼이며 {@code createdBy} 가 아니다.
 */
public enum RuleType {

	/** 사용자가 만든 규칙. 되돌릴 수 있다. */
	USER_INPUT,

	/** 내장 사전이 만든 규칙. 되돌릴 사용자 결정이 없으므로 {@code 409} 다. */
	MERCHANT_RULE
}
