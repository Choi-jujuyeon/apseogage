package com.ssafy.apseogage.simulation.engine.domain;

import java.time.LocalDate;
import java.util.Objects;

/**
 * 엔진 입력으로 들어오는 현금흐름 한 건.
 *
 * <p>Financial Twin Snapshot 에서 온 값이거나(=이미 확정된 관측·예정),
 * Decision Card 가 만들어낸 계획값이다. 엔진은 이 둘을 <b>같은 방식으로</b> 다룬다.
 * 다르게 다루면 "기준 미래 vs 시나리오" 비교(FR-SIM-011)에서 차이가 어디서 왔는지 알 수 없다.
 *
 * @param date 발생일
 * @param amount 유입은 양수, 유출은 음수
 * @param origin 이 흐름이 어디서 왔는지 (FR-SIM-012 기여도 계산의 근거)
 */
public record CashflowEntry(LocalDate date, Money amount, Origin origin) {

	public CashflowEntry {
		Objects.requireNonNull(date, "date");
		Objects.requireNonNull(amount, "amount");
		Objects.requireNonNull(origin, "origin");
	}

	/**
	 * 현금흐름의 출처.
	 *
	 * <p>CLAUDE.md §14 의 현금흐름 상태값과 대응한다.
	 * {@code SCENARIO} 만 시나리오가 만들어낸 값이고 나머지는 Twin 에서 온 값이다.
	 */
	public enum Origin {
		/** 실제로 일어난 입출금. */
		OBSERVED,
		/** 정산 예정 등 확정 예상 (BR-002). */
		EXPECTED,
		/** 반복 패턴에서 나온 계획값. */
		PLANNED,
		/** Decision Card 가 만들어낸 값. */
		SCENARIO
	}
}
