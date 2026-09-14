package com.ssafy.apseogage.financial.transaction.domain;

/** 분류 규칙의 상태 ({@code TX-03} · {@code TX-04}). */
public enum RuleStatus {

	ACTIVE,

	/**
	 * 되돌려진 규칙.
	 *
	 * <p>행을 지우지 않는다 — 감사 이력이 남아야 한다 ({@code FR-DATA-013}). 부분 유니크
	 * 인덱스가 {@code ACTIVE} 만 보므로, 되돌린 뒤 같은 거래처에 규칙을 다시 만들 수 있다.
	 */
	REVERTED
}
