package com.ssafy.apseogage.simulation.engine.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@link MonthlyGoals} — BE-024, Spec 2026-09-11-dashboard-goal-metrics, BR-046.
 */
class MonthlyGoalsTest {

	private static final OperatingPolicy KEEP_RESERVE_30 = new OperatingPolicy(
			OperatingPolicy.ProfileType.KEEP_RESERVE, new BigDecimal("0.30"),
			"BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908");

	private static final OperatingPolicy MAX_REVENUE = new OperatingPolicy(
			OperatingPolicy.ProfileType.MAX_REVENUE, null,
			"BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908");

	@Test
	@DisplayName("KEEP_RESERVE 에서 targetBalance = max(wish, revenue×ratio) — wish 가 큰 달과 revenue×ratio 가 큰 달이 섞여도 각 달마다 정확하다")
	void keepReserveTakesMaxPerMonth() {
		List<Money> revenue = new ArrayList<>(Collections.nCopies(12, Money.of(1_000_000L)));
		revenue.set(0, Money.of(10_000_000L)); // 0.30 * 10,000,000 = 3,000,000 > wish(2,000,000)
		Money wish = Money.of(2_000_000L);

		MonthlyGoals goals = MonthlyGoals.of(KEEP_RESERVE_30, revenue, wish);

		assertThat(goals).isNotNull();
		// 0번째 달: revenue×ratio(3,000,000) > wish(2,000,000) → 3,000,000
		assertThat(goals.targetBalance().get(0)).isEqualTo(Money.of(3_000_000L));
		// 1번째 달: revenue×ratio(300,000) < wish(2,000,000) → wish 2,000,000
		assertThat(goals.targetBalance().get(1)).isEqualTo(Money.of(2_000_000L));
	}

	@Test
	@DisplayName("MAX_REVENUE 에서 targetBalance = wish 12칸이다 (비율 항 0)")
	void maxRevenueUsesWishOnly() {
		Money wish = Money.of(2_500_000L);
		MonthlyGoals goals = MonthlyGoals.of(MAX_REVENUE, null, wish);

		assertThat(goals).isNotNull();
		assertThat(goals.targetBalance()).hasSize(12);
		assertThat(goals.targetBalance()).allMatch(m -> m.equals(wish));
	}

	@Test
	@DisplayName("KEEP_RESERVE 인데 baselineRevenue 가 없으면 null 을 반환한다 — 0원으로 채우지 않는다")
	void keepReserveWithoutBaselineRevenueReturnsNull() {
		MonthlyGoals goals = MonthlyGoals.of(KEEP_RESERVE_30, null, Money.of(1_000_000L));
		assertThat(goals).isNull();
	}

	@Test
	@DisplayName("KEEP_RESERVE 인데 baselineRevenue 가 11칸이면 null 을 반환한다")
	void keepReserveWithElevenMonthsReturnsNull() {
		List<Money> revenue = new ArrayList<>(Collections.nCopies(11, Money.of(1_000_000L)));
		assertThat(MonthlyGoals.of(KEEP_RESERVE_30, revenue, Money.of(1_000_000L))).isNull();
	}

	@Test
	@DisplayName("KEEP_RESERVE 인데 baselineRevenue 가 13칸이면 null 을 반환한다")
	void keepReserveWithThirteenMonthsReturnsNull() {
		List<Money> revenue = new ArrayList<>(Collections.nCopies(13, Money.of(1_000_000L)));
		assertThat(MonthlyGoals.of(KEEP_RESERVE_30, revenue, Money.of(1_000_000L))).isNull();
	}

	@Test
	@DisplayName("targetBalance 가 12칸이 아니면 레코드 생성을 거부한다")
	void constructorRejectsWrongSize() {
		assertThatThrownBy(() -> new MonthlyGoals(KEEP_RESERVE_30, null, Money.ZERO,
				List.of(Money.of(1_000_000L))))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
