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

	/** V2 {@code scenario_version_operating_policy_ck}가 요구하는 고정 리터럴 (BE-032 REVIEW HIGH-1). */
	public static final String BASIS_BASELINE_REVENUE = "BASELINE_REVENUE";
	public static final String TARGET_METRIC_MONTH_END_CASH_BALANCE = "MONTH_END_CASH_BALANCE";
	public static final String POLICY_VERSION_V6_20260908 = "V6_20260908";

	public OperatingPolicy {
		Objects.requireNonNull(profileType, "profileType");
		Objects.requireNonNull(basis, "basis");
		Objects.requireNonNull(targetMetric, "targetMetric");
		Objects.requireNonNull(policyVersion, "policyVersion");

		// BE-032 REVIEW HIGH-1 — basis/targetMetric/policyVersion 는 계약상 상수다. requireNonNull 만으로는
		// 임의 문자열이 통과해 toJson() 의 손조립 JSON에 그대로 이스케이프 없이 들어간다. 값 자체를 고정
		// 리터럴로 강제하면 따옴표·중복 키를 심을 자유도가 애초에 없어진다 — DB CHECK 이전에 여기서 막는다.
		if (!BASIS_BASELINE_REVENUE.equals(basis)) {
			throw new IllegalArgumentException("basis 는 " + BASIS_BASELINE_REVENUE + " 여야 한다: " + basis);
		}
		if (!TARGET_METRIC_MONTH_END_CASH_BALANCE.equals(targetMetric)) {
			throw new IllegalArgumentException(
					"targetMetric 은 " + TARGET_METRIC_MONTH_END_CASH_BALANCE + " 여야 한다: " + targetMetric);
		}
		if (!POLICY_VERSION_V6_20260908.equals(policyVersion)) {
			throw new IllegalArgumentException(
					"policyVersion 은 " + POLICY_VERSION_V6_20260908 + " 여야 한다: " + policyVersion);
		}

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

	/**
	 * {@code scenario_version.operating_policy} 저장용 JSON (BE-032,
	 * Spec 2026-09-14-be032-operating-policy-and-card-schedule-storage).
	 *
	 * <p>V2 {@code scenario_version_operating_policy_ck}가 요구하는 5개 키
	 * ({@code profileType}·{@code reserveRatio}·{@code basis}·{@code targetMetric}·
	 * {@code policyVersion})만 채운다. {@code basis}·{@code targetMetric}·{@code policyVersion}은
	 * canonical 생성자가 고정 리터럴로만 강제하므로(REVIEW HIGH-1) 이 문자열 연결에 따옴표·중복 키가
	 * 섞일 수 없다 — 객체가 존재한다는 사실 자체가 이미 안전한 값임을 보장한다. {@code toJson()}이
	 * Jackson 대신 손으로 조립하는 이유는 {@code application.yml}의
	 * {@code spring.jackson.default-property-inclusion: non_null} 때문이다 — ObjectMapper로 바꾸면
	 * {@code MAX_REVENUE}의 {@code reserveRatio":null} 키 자체가 생략되어 V2 CHECK의
	 * {@code ?& ARRAY[...'reserveRatio'...]} 조건에 걸려 저장이 항상 실패한다.
	 */
	public String toJson() {
		String ratio = reserveRatio == null ? "null" : reserveRatio.toPlainString();
		return "{\"profileType\":\"" + profileType + "\",\"reserveRatio\":" + ratio
				+ ",\"basis\":\"" + basis + "\",\"targetMetric\":\"" + targetMetric
				+ "\",\"policyVersion\":\"" + policyVersion + "\"}";
	}
}
