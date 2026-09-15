package com.ssafy.apseogage.simulation.engine.domain;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 월별 보유 목표 평가 (BE-024, Spec 2026-09-11-dashboard-goal-metrics, prototype-v6.md §3).
 *
 * <p>{@code minimumGoalMargin}은 {@link MonthlyRisk#minimumGoalMargin()}을 <b>인용</b>할 뿐 다시
 * 계산하지 않는다(Spec §핵심 설계 1) — 두 번 계산하면 SIM-02 응답 안에서 {@code monthlyRisk}와
 * {@code goalEvaluation}의 같은 값이 갈릴 수 있다. 대신 생성자에서
 * {@code min(monthly[].endingBalance - monthly[].targetBalance)}와 인용값이 같은지 검증하고,
 * 다르면 {@link IllegalArgumentException}이다 — Worker는 이 예외를 {@code ENGINE_ERROR}로 옮긴다.
 *
 * <p>{@code totalRevenue}·{@code totalOperatingResult}는 이 Spec의 생산 범위 밖이다(OQ-036) —
 * 항상 {@code null}이고 0으로 가장하지 않는다. {@code hardConstraintsSatisfied}는 BE-034부터
 * {@link MonthlyRisk#firstCashGapMonth()}로 채운다 — Hard Constraint는 Cash Gap 하나이며(OQ-042
 * 2안, BR-005·BR-046) 월말 보유 목표 미달은 이 값에 포함하지 않는다(아래 {@code shortfallMonthCount}가
 * 그 몫이다).
 *
 * @param monthly 기준월 포함 12개(목표를 평가할 수 없으면 빈 리스트)
 * @param shortfallMonthCount {@code shortfall > 0}인 월 수
 * @param totalShortfall 월별 {@code shortfall} 합계. 대출 필요액·최대 부족액이 아니다
 * @param minimumGoalMargin {@link MonthlyRisk#minimumGoalMargin()}의 인용값. 평가 불가면 {@code null}
 * @param totalRevenue 12개월 계획 매출 합계. 생산자가 없어 항상 {@code null} (OQ-036)
 * @param totalOperatingResult 모델 포함 운영손익 합계. 생산자가 없어 항상 {@code null} (OQ-036)
 * @param hardConstraintsSatisfied Cash Gap(월말 잔액 &lt; 0원) 미발생 여부. {@code status=NOT_EVALUABLE}면
 *     {@code null} (BE-034, FR-SIM-005·BR-005)
 * @param status MET / TARGET_SHORTFALL / INFEASIBLE / NOT_EVALUABLE
 * @param riskResolution DAILY / MONTHLY / MIXED. 이 계산 경로는 항상 {@code MONTHLY}
 * @param limitations 평가 한계 목록
 */
public record GoalEvaluation(
		List<MonthlyGoal> monthly,
		int shortfallMonthCount,
		Money totalShortfall,
		Money minimumGoalMargin,
		Long totalRevenue,
		Long totalOperatingResult,
		Boolean hardConstraintsSatisfied,
		Status status,
		String riskResolution,
		List<String> limitations) {

	public GoalEvaluation {
		Objects.requireNonNull(monthly, "monthly");
		Objects.requireNonNull(totalShortfall, "totalShortfall");
		Objects.requireNonNull(status, "status");
		Objects.requireNonNull(riskResolution, "riskResolution");
		Objects.requireNonNull(limitations, "limitations");
		if (shortfallMonthCount < 0) {
			throw new IllegalArgumentException("shortfallMonthCount 는 음수일 수 없다: " + shortfallMonthCount);
		}
		monthly = List.copyOf(monthly);
		limitations = List.copyOf(limitations);

		if (status != Status.NOT_EVALUABLE) {
			Money recomputed = null;
			for (MonthlyGoal row : monthly) {
				Money margin = row.endingBalance().minus(row.targetBalance());
				if (recomputed == null || margin.isLessThan(recomputed)) {
					recomputed = margin;
				}
			}
			if (!Objects.equals(recomputed, minimumGoalMargin)) {
				throw new IllegalArgumentException(
						"minimumGoalMargin 이 monthly[] 재계산 값과 다르다: 인용=" + minimumGoalMargin
								+ ", 재계산=" + recomputed);
			}
		}
	}

	/**
	 * {@link MonthlyProjection} + {@link MonthlyGoals} + {@link MonthlyRisk}로 평가한다.
	 *
	 * @param policy 운영 유형 정책. {@code null}(BASELINE)이면 {@code null}을 반환한다
	 * @param goals 월별 보유 목표. {@code baselineRevenue}가 없어 {@code null}이면 {@code NOT_EVALUABLE}
	 * @return {@code policy}가 {@code null}이면 {@code null}
	 */
	public static GoalEvaluation evaluate(
			OperatingPolicy policy, MonthlyGoals goals, MonthlyProjection projection, MonthlyRisk risk) {
		Objects.requireNonNull(projection, "projection");
		Objects.requireNonNull(risk, "risk");

		if (policy == null) {
			return null;
		}
		if (goals == null) {
			return new GoalEvaluation(List.of(), 0, Money.ZERO, null, null, null, null,
					Status.NOT_EVALUABLE, "MONTHLY",
					List.of("baselineRevenue 12칸이 없어 목표를 평가할 수 없습니다 (OQ-031)."));
		}

		List<MonthlyProjection.Month> months = projection.months();
		List<Money> targets = goals.targetBalance();
		if (months.size() != targets.size()) {
			throw new IllegalArgumentException(
					"months 와 targetBalance 의 칸 수가 다르다: " + months.size() + " vs " + targets.size());
		}
		List<Money> baselineRevenue = goals.baselineRevenue();

		List<MonthlyGoal> monthly = new ArrayList<>(months.size());
		int shortfallCount = 0;
		Money totalShortfall = Money.ZERO;
		for (int i = 0; i < months.size(); i++) {
			MonthlyProjection.Month month = months.get(i);
			Money target = targets.get(i);
			Money rawShortfall = target.minus(month.endingBalance());
			Money shortfall = rawShortfall.isNegative() ? Money.ZERO : rawShortfall;
			if (shortfall.won() > 0) {
				shortfallCount++;
			}
			totalShortfall = totalShortfall.plus(shortfall);
			Money revenue = baselineRevenue == null ? null : baselineRevenue.get(i);
			monthly.add(new MonthlyGoal(
					month.month(), revenue, goals.storeReserveWish(), target, month.endingBalance(), shortfall));
		}

		Status status = shortfallCount > 0 ? Status.TARGET_SHORTFALL : Status.MET;
		Boolean hardConstraintsSatisfied = risk.firstCashGapMonth() == null;
		return new GoalEvaluation(monthly, shortfallCount, totalShortfall, risk.minimumGoalMargin(),
				null, null, hardConstraintsSatisfied, status, "MONTHLY", List.of());
	}

	/** MET / TARGET_SHORTFALL / INFEASIBLE / NOT_EVALUABLE (prototype-v6.md §3). */
	public enum Status {
		MET,
		TARGET_SHORTFALL,
		INFEASIBLE,
		NOT_EVALUABLE
	}

	/**
	 * 한 달 목표 평가 행.
	 *
	 * @param month 예측 월
	 * @param baselineRevenue 목표선 분모. 없으면 {@code null}
	 * @param storeReserveWish 해당 실행에서 확인한 사업장 희망 잔액
	 * @param targetBalance {@code max(storeReserveWish, baselineRevenue × ratio)}, MAX_REVENUE 는 비율 항 0
	 * @param endingBalance 계획 월말 현금 잔액
	 * @param shortfall {@code max(0, targetBalance - endingBalance)}
	 */
	public record MonthlyGoal(
			YearMonth month,
			Money baselineRevenue,
			Money storeReserveWish,
			Money targetBalance,
			Money endingBalance,
			Money shortfall) {

		public MonthlyGoal {
			Objects.requireNonNull(month, "month");
			Objects.requireNonNull(storeReserveWish, "storeReserveWish");
			Objects.requireNonNull(targetBalance, "targetBalance");
			Objects.requireNonNull(endingBalance, "endingBalance");
			Objects.requireNonNull(shortfall, "shortfall");
		}
	}
}
