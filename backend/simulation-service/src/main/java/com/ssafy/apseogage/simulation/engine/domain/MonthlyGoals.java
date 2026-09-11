package com.ssafy.apseogage.simulation.engine.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 월별 보유 목표 12칸 (BE-024, Spec 2026-09-11-dashboard-goal-metrics, BR-046).
 *
 * <p>{@code targetBalance[i] = max(storeReserveWish, baselineRevenue[i] × reserveRatio)}이고
 * {@code MAX_REVENUE}는 비율 항이 0이라 {@code targetBalance[i] = storeReserveWish}다.
 *
 * <p>{@code baselineRevenue}가 없거나(전체 {@code null}) 12칸이 아니면 목표를 만들지 않는다
 * ({@link #of}가 {@code null}을 반환한다) — 0원·추정으로 채우지 않는다(OQ-031·OQ-036,
 * Spec §핵심 설계 3). {@code MAX_REVENUE}는 {@code baselineRevenue} 유무와 무관하게 항상
 * 목표를 만든다 — 비율 항 자체가 0이라 매출을 참조하지 않기 때문이다.
 *
 * <p>비율 곱은 {@code BigDecimal(revenue).multiply(ratio)}로 한 번에 계산해 원 단위로
 * {@code HALF_UP} 반올림한 뒤 {@link Money}로 되돌린다 — 중간값을 {@code double}로 두지 않는다
 * (Spec §핵심 설계 6).
 *
 * @param policy 이 목표를 만든 운영 유형 정책
 * @param baselineRevenue 월별 기본 예상 매출 12칸. 없으면 {@code null}
 * @param storeReserveWish 사업장 최소 유지 희망 잔액
 * @param targetBalance 월말 보유 목표 12칸
 */
public record MonthlyGoals(
		OperatingPolicy policy,
		List<Money> baselineRevenue,
		Money storeReserveWish,
		List<Money> targetBalance) {

	public MonthlyGoals {
		Objects.requireNonNull(policy, "policy");
		Objects.requireNonNull(storeReserveWish, "storeReserveWish");
		Objects.requireNonNull(targetBalance, "targetBalance");
		if (targetBalance.size() != 12) {
			throw new IllegalArgumentException("targetBalance 는 정확히 12칸이어야 한다: " + targetBalance.size());
		}
		targetBalance = List.copyOf(targetBalance);
		if (baselineRevenue != null) {
			if (baselineRevenue.size() != 12) {
				throw new IllegalArgumentException(
						"baselineRevenue 는 정확히 12칸이어야 한다: " + baselineRevenue.size());
			}
			baselineRevenue = List.copyOf(baselineRevenue);
		}
	}

	/**
	 * BR-046에 따라 월별 보유 목표 12칸을 만든다.
	 *
	 * @return {@code KEEP_RESERVE}인데 {@code baselineRevenue}가 없거나 12칸이 아니면 {@code null}.
	 *     그 외에는 목표 12칸을 담은 {@link MonthlyGoals}
	 */
	public static MonthlyGoals of(OperatingPolicy policy, List<Money> baselineRevenue, Money storeReserveWish) {
		Objects.requireNonNull(policy, "policy");
		Objects.requireNonNull(storeReserveWish, "storeReserveWish");

		if (policy.profileType() == OperatingPolicy.ProfileType.MAX_REVENUE) {
			// storeReserveWish 는 MonthlyProjectionInput 의 canonical 생성자가 이미 음수를 거부해
			// 이 지점에는 음수가 도달하지 않는다 — 클램프는 도달 불가 방어 코드였다 (CLAUDE.md §8).
			Money target = storeReserveWish;
			List<Money> targets = new ArrayList<>(java.util.Collections.nCopies(12, target));
			return new MonthlyGoals(policy, baselineRevenue, storeReserveWish, targets);
		}

		// KEEP_RESERVE — baselineRevenue 는 필수 입력이다. 없으면 추정하지 않고 null 을 반환한다.
		if (baselineRevenue == null || baselineRevenue.size() != 12) {
			return null;
		}

		BigDecimal ratio = policy.reserveRatio();
		List<Money> targets = new ArrayList<>(12);
		for (int i = 0; i < 12; i++) {
			Money revenue = Objects.requireNonNull(baselineRevenue.get(i), "baselineRevenue[" + i + "]");
			BigDecimal revenueTerm = BigDecimal.valueOf(revenue.won())
					.multiply(ratio)
					.setScale(0, RoundingMode.HALF_UP);
			Money revenueTargetMoney = Money.of(revenueTerm.longValueExact());
			Money target = storeReserveWish.isLessThan(revenueTargetMoney) ? revenueTargetMoney : storeReserveWish;
			targets.add(target);
		}
		return new MonthlyGoals(policy, baselineRevenue, storeReserveWish, targets);
	}
}
