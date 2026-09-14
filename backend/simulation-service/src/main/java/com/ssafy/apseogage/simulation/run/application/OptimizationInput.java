package com.ssafy.apseogage.simulation.run.application;

import com.ssafy.apseogage.simulation.engine.domain.Money;
import java.math.BigDecimal;
import java.util.Map;

/**
 * 접수 시 고정된 OPTIMIZATION Job 입력 Snapshot 의 해석 (CARD-06 Body → 탐색 인자).
 *
 * <p>{@link SimulationInput}과 같은 이유로 같은 잠정 경로를 쓴다 — {@code minimumReserve}는
 * Scenario/Store 설정 도메인이 붙기 전까지 {@code input.minimumReserve}로 받는다(BR-006/046).
 * 운영 유형 정책({@code operatingPolicy})은 이 입력에서 다시 읽지 않는다 — CARD-06/07이 이미
 * {@code scenario_version.operating_policy}에 저장한 값을 Worker가 그대로 읽는다(단일 정본).
 *
 * @param minimumReserve 사업장 희망 잔액(BR-046). 없으면 0원
 * @param tolerance 사전식 순위 1단계의 허용오차. 기본값 {@code 0.05}(5%) — Spec
 *     2026-09-14-be033-auto-placement-candidate-search §5 (2026-09-14 확정, 사용자 결정)
 */
public record OptimizationInput(Money minimumReserve, BigDecimal tolerance) {

	private static final BigDecimal DEFAULT_TOLERANCE = new BigDecimal("0.05");

	/**
	 * @throws IllegalArgumentException 범위·형식 위반 — 호출자가 {@code INVALID_JOB_INPUT}으로 옮긴다
	 */
	public static OptimizationInput parse(Map<String, Object> input) {
		Map<String, Object> in = input == null ? Map.of() : input;

		long reserve = longOf(in.get("minimumReserve"), 0L);
		if (reserve < 0) {
			throw new IllegalArgumentException("minimumReserve 는 음수일 수 없다: " + reserve);
		}

		BigDecimal tolerance = decimalOf(in.get("tolerance"), DEFAULT_TOLERANCE);
		if (tolerance.signum() < 0) {
			throw new IllegalArgumentException("tolerance 는 음수일 수 없다: " + tolerance);
		}

		return new OptimizationInput(Money.of(reserve), tolerance);
	}

	private static long longOf(Object v, long fallback) {
		if (v == null) {
			return fallback;
		}
		if (v instanceof Integer || v instanceof Long) {
			return ((Number) v).longValue();
		}
		if (v instanceof Number n && n.doubleValue() == Math.rint(n.doubleValue())) {
			return n.longValue();
		}
		throw new IllegalArgumentException("정수 금액이 아니다: " + v);
	}

	private static BigDecimal decimalOf(Object v, BigDecimal fallback) {
		if (v == null) {
			return fallback;
		}
		if (v instanceof Number n) {
			return new BigDecimal(n.toString());
		}
		throw new IllegalArgumentException("숫자가 아니다: " + v);
	}
}
