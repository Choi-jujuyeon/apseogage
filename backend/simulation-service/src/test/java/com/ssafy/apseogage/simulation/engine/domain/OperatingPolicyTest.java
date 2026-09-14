package com.ssafy.apseogage.simulation.engine.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@link OperatingPolicy} — BE-024, Spec 2026-09-11-dashboard-goal-metrics, FR-SCN-027, BR-040.
 */
class OperatingPolicyTest {

	@Test
	@DisplayName("KEEP_RESERVE 는 reserveRatio 0.10~0.70 이면 생성된다")
	void keepReserveWithinRangeIsValid() {
		OperatingPolicy policy = new OperatingPolicy(OperatingPolicy.ProfileType.KEEP_RESERVE,
				new BigDecimal("0.30"), "BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908");
		assertThat(policy.reserveRatio()).isEqualByComparingTo("0.30");
	}

	@Test
	@DisplayName("MAX_REVENUE 는 reserveRatio 가 null 이어야 한다")
	void maxRevenueRequiresNullRatio() {
		OperatingPolicy policy = new OperatingPolicy(OperatingPolicy.ProfileType.MAX_REVENUE,
				null, "BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908");
		assertThat(policy.reserveRatio()).isNull();
	}

	@Test
	@DisplayName("reserveRatio 가 0.09 면 거부한다")
	void ratioBelowMinimumRejected() {
		assertThatThrownBy(() -> new OperatingPolicy(OperatingPolicy.ProfileType.KEEP_RESERVE,
				new BigDecimal("0.09"), "BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908"))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("reserveRatio 가 0.71 이면 거부한다")
	void ratioAboveMaximumRejected() {
		assertThatThrownBy(() -> new OperatingPolicy(OperatingPolicy.ProfileType.KEEP_RESERVE,
				new BigDecimal("0.71"), "BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908"))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("KEEP_RESERVE 인데 reserveRatio 가 null 이면 거부한다")
	void keepReserveNullRatioRejected() {
		assertThatThrownBy(() -> new OperatingPolicy(OperatingPolicy.ProfileType.KEEP_RESERVE,
				null, "BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908"))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("MAX_REVENUE 인데 reserveRatio 가 null 이 아니면 거부한다")
	void maxRevenueNonNullRatioRejected() {
		assertThatThrownBy(() -> new OperatingPolicy(OperatingPolicy.ProfileType.MAX_REVENUE,
				new BigDecimal("0.30"), "BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908"))
				.isInstanceOf(IllegalArgumentException.class);
	}

	// --- REVIEW HIGH-1 — basis/targetMetric/policyVersion 는 고정 리터럴만 허용한다.
	// toJson() 이 이 값들을 이스케이프 없이 문자열 연결하므로, 임의 값을 record 생성 시점에
	// 막아야 저장 단계에서 따옴표·중복 키를 심는 JSON 인젝션이 원천 불가능해진다. ---

	@Test
	@DisplayName("basis 가 BASELINE_REVENUE 가 아니면 거부한다")
	void wrongBasisRejected() {
		assertThatThrownBy(() -> new OperatingPolicy(OperatingPolicy.ProfileType.MAX_REVENUE,
				null, "OTHER_BASIS", "MONTH_END_CASH_BALANCE", "V6_20260908"))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("basis 에 따옴표·중복 키를 심어도 거부한다 (JSON 인젝션 시도)")
	void basisWithInjectedJsonRejected() {
		assertThatThrownBy(() -> new OperatingPolicy(OperatingPolicy.ProfileType.MAX_REVENUE,
				null, "BASELINE_REVENUE\",\"profileType\":\"KEEP_RESERVE", "MONTH_END_CASH_BALANCE", "V6_20260908"))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("targetMetric 이 MONTH_END_CASH_BALANCE 가 아니면 거부한다")
	void wrongTargetMetricRejected() {
		assertThatThrownBy(() -> new OperatingPolicy(OperatingPolicy.ProfileType.MAX_REVENUE,
				null, "BASELINE_REVENUE", "OTHER_METRIC", "V6_20260908"))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("policyVersion 이 V6_20260908 이 아니면 거부한다")
	void wrongPolicyVersionRejected() {
		assertThatThrownBy(() -> new OperatingPolicy(OperatingPolicy.ProfileType.MAX_REVENUE,
				null, "BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V5_OLD"))
				.isInstanceOf(IllegalArgumentException.class);
	}

	// --- toJson() 왕복 확인 ---

	@Test
	@DisplayName("toJson() 은 KEEP_RESERVE 의 5개 키를 정확히 담는다")
	void toJsonContainsAllFiveKeysForKeepReserve() {
		OperatingPolicy policy = new OperatingPolicy(OperatingPolicy.ProfileType.KEEP_RESERVE,
				new BigDecimal("0.30"), "BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908");
		assertThat(policy.toJson()).isEqualTo(
				"{\"profileType\":\"KEEP_RESERVE\",\"reserveRatio\":0.30,\"basis\":\"BASELINE_REVENUE\","
						+ "\"targetMetric\":\"MONTH_END_CASH_BALANCE\",\"policyVersion\":\"V6_20260908\"}");
	}

	@Test
	@DisplayName("toJson() 은 MAX_REVENUE 의 reserveRatio 를 null 로 명시한다")
	void toJsonKeepsExplicitNullReserveRatioForMaxRevenue() {
		OperatingPolicy policy = new OperatingPolicy(OperatingPolicy.ProfileType.MAX_REVENUE,
				null, "BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908");
		assertThat(policy.toJson()).contains("\"reserveRatio\":null");
	}
}
