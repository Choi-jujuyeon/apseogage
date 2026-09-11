package com.ssafy.apseogage.simulation.engine.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * 운영 유형 정책 Snapshot (BE-024, Spec 2026-09-11-dashboard-goal-metrics, FR-SCN-027, BR-040).
 *
 * <p>{@code KEEP_RESERVE}는 기본 예상 월매출 × 확인한 비율을 월말 현금 보유 목표로 쓰고,
 * {@code MAX_REVENUE}는 비율 항이 없다(비율 항은 0). 이 값 자체는 {@link SimulationEngine#runMonthly}의
 * {@code entries}에 어떤 영향도 주지 않는다(FR-SCN-028) — {@link MonthlyGoals}가 이 정책으로 목표
 * 12칸을 만들어 평가선으로만 쓴다.
 *
 * <p>V2 {@code scenario_version_operating_policy_ck} 제약과 같은 규칙을 타입으로도 강제한다 —
 * DB CHECK가 이미 거부하는 값이 계산 경로에 들어오지 않게 한다.
 *
 * @param profileType KEEP_RESERVE / MAX_REVENUE
 * @param reserveRatio KEEP_RESERVE면 0.10~0.70 필수, MAX_REVENUE면 null 필수
 * @param basis 목표 산정 기준. 계획 적용 전 월별 예상 매출(BASELINE_REVENUE)
 * @param targetMetric 목표 지표. 월말 현금 보유(MONTH_END_CASH_BALANCE)
 * @param policyVersion 결과·구형 입력 이행 식별 버전
 */
public record OperatingPolicy(
		ProfileType profileType,
		BigDecimal reserveRatio,
		String basis,
		String targetMetric,
		String policyVersion) {

	public static final BigDecimal MIN_RESERVE_RATIO = new BigDecimal("0.10");
	public static final BigDecimal MAX_RESERVE_RATIO = new BigDecimal("0.70");

	public OperatingPolicy {
		Objects.requireNonNull(profileType, "profileType");
		Objects.requireNonNull(basis, "basis");
		Objects.requireNonNull(targetMetric, "targetMetric");
		Objects.requireNonNull(policyVersion, "policyVersion");

		if (profileType == ProfileType.KEEP_RESERVE) {
			if (reserveRatio == null) {
				throw new IllegalArgumentException("KEEP_RESERVE 는 reserveRatio 가 필수다");
			}
			if (reserveRatio.compareTo(MIN_RESERVE_RATIO) < 0 || reserveRatio.compareTo(MAX_RESERVE_RATIO) > 0) {
				throw new IllegalArgumentException(
						"reserveRatio 는 0.10~0.70 이어야 한다: " + reserveRatio);
			}
		} else if (reserveRatio != null) {
			throw new IllegalArgumentException("MAX_REVENUE 는 reserveRatio 가 null 이어야 한다: " + reserveRatio);
		}
	}

	/** BR-040 — 기본 예측과 사용자 효과 가정은 바꾸지 않는 두 운영 유형. */
	public enum ProfileType {
		KEEP_RESERVE,
		MAX_REVENUE
	}
}
