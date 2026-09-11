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
}
