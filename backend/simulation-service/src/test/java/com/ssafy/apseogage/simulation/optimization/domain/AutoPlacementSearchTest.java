package com.ssafy.apseogage.simulation.optimization.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.apseogage.simulation.card.domain.CardEffectSnapshot;
import com.ssafy.apseogage.simulation.engine.domain.CashflowEntry;
import com.ssafy.apseogage.simulation.engine.domain.Money;
import com.ssafy.apseogage.simulation.engine.domain.MonthlyProjectionInput;
import com.ssafy.apseogage.simulation.engine.domain.OperatingPolicy;
import com.ssafy.apseogage.simulation.optimization.domain.CandidateEvaluator.ResolvedCard;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link AutoPlacementSearch} — 전수 탐색 실행기 (BE-033 Spec §구현범위 1·4·7). */
class AutoPlacementSearchTest {

	private static final LocalDate BASE = LocalDate.of(2026, 9, 1);
	private static final YearMonth BASE_MONTH = YearMonth.of(2026, 9);
	private static final YearMonth LATEST_COVERED = BASE_MONTH.plusMonths(11);

	private static MonthlyProjectionInput baselineInput(Money opening) {
		return baselineInput(opening, List.of());
	}

	private static MonthlyProjectionInput baselineInput(Money opening, List<CashflowEntry> entries) {
		return new MonthlyProjectionInput(
				1L, 1L, BASE, BASE, opening, opening, Money.ZERO, Money.ZERO,
				Money.of(500_000L), null, LATEST_COVERED.atEndOfMonth(), "HIGH", List.of(), entries);
	}

	private static CardEffectSnapshot oneTimeExpense(long amount) {
		return CardEffectSnapshot.builder()
				.name("expense")
				.inputMode("DIRECT")
				.valueType("AMOUNT")
				.recurrence("NONE")
				.displayOrder(0)
				.effectSource("USER")
				.userConfirmed(true)
				.effectRole("DIRECT")
				.enabled(true)
				.valueDirection("INCREASE")
				.valueOperation("DELTA")
				.scopeType("STORE")
				.changeCause("COST_CHANGE")
				.effectType("ONE_TIME")
				.unit("AMOUNT")
				.direction("OUT")
				.amount(amount)
				.periodAnchor("EACH_EXECUTION")
				.startOffsetMonth(0)
				.durationMonths(1)
				.build();
	}

	private static OperatingPolicy keepReserve() {
		return new OperatingPolicy(OperatingPolicy.ProfileType.KEEP_RESERVE, new BigDecimal("0.10"),
				"BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908");
	}

	private static List<Money> flatRevenue(long won) {
		return Collections.nCopies(12, Money.of(won));
	}

	@Test
	@DisplayName("허용월 여러 개인 카드 하나를 완전 탐색하면 잔액이 가장 넉넉한 월이 1등이다")
	void picksBestMonthAmongCandidates() {
		Map<String, List<YearMonth>> ranked = Map.of(
				"card_a", List.of(YearMonth.of(2026, 10), YearMonth.of(2026, 11)));
		Map<String, List<CardEffectSnapshot>> effects = Map.of("card_a", List.of(oneTimeExpense(1_000_000L)));

		AutoPlacementSearch.Input input = new AutoPlacementSearch.Input(
				List.of(), ranked, effects, baselineInput(Money.of(10_000_000L)), LATEST_COVERED,
				keepReserve(), flatRevenue(10_000_000L), null, null, Money.of(1_000_000L),
				BigDecimal.ZERO, false, () -> false);

		AutoPlacementSearch.Result result = AutoPlacementSearch.run(input);

		assertThat(result.resultState()).isEqualTo(OptimizationResultState.OPTIMAL);
		assertThat(result.generatedCandidates()).isEqualTo(2);
		assertThat(result.evaluatedCandidates()).isEqualTo(2);
		assertThat(result.rejectedByConstraint()).isEqualTo(0);
		assertThat(result.rankedCandidates()).isNotEmpty();
		assertThat(result.searchComplete()).isTrue();
	}

	@Test
	@DisplayName("잠긴/직접 선택 카드(fixedCards)는 모든 후보에 그대로 포함된다")
	void fixedCardsAppearInEveryCandidate() {
		ResolvedCard locked = new ResolvedCard("card_locked", "직원 채용", List.of(oneTimeExpense(500_000L)),
				List.of(YearMonth.of(2026, 9)));
		Map<String, List<YearMonth>> ranked = Map.of("card_a", List.of(YearMonth.of(2026, 10)));
		Map<String, List<CardEffectSnapshot>> effects = Map.of("card_a", List.of(oneTimeExpense(1_000_000L)));

		AutoPlacementSearch.Input input = new AutoPlacementSearch.Input(
				List.of(locked), ranked, effects, baselineInput(Money.of(10_000_000L)), LATEST_COVERED,
				keepReserve(), flatRevenue(10_000_000L), null, null, Money.of(1_000_000L),
				BigDecimal.ZERO, false, () -> false);

		AutoPlacementSearch.Result result = AutoPlacementSearch.run(input);

		assertThat(result.generatedCandidates()).isEqualTo(1);
		assertThat(result.evaluatedCandidates()).isEqualTo(1);
	}

	@Test
	@DisplayName("Cash Gap 을 만드는 후보는 제거되고 rejectedByConstraint 에 잡힌다")
	void rejectsCandidateWithCashGap() {
		Map<String, List<YearMonth>> ranked = Map.of(
				"card_a", List.of(YearMonth.of(2026, 9), YearMonth.of(2026, 10)));
		// 9월에 배치하면 시작 잔액(50만)만으로 500만을 못 대므로 Cash Gap 이 난다.
		// 10월에는 그 달에 600만 유입이 같이 들어와 순유입이 남아 Gap 이 안 난다.
		Map<String, List<CardEffectSnapshot>> effects = Map.of("card_a", List.of(oneTimeExpense(5_000_000L)));
		List<CashflowEntry> baselineFlows = List.of(
				new CashflowEntry(YearMonth.of(2026, 10).atDay(5), Money.of(6_000_000L),
						CashflowEntry.Origin.EXPECTED, null, null, null));

		AutoPlacementSearch.Input input = new AutoPlacementSearch.Input(
				List.of(), ranked, effects, baselineInput(Money.of(500_000L), baselineFlows), LATEST_COVERED,
				keepReserve(), flatRevenue(10_000_000L), null, null, Money.of(1_000_000L),
				BigDecimal.ZERO, false, () -> false);

		AutoPlacementSearch.Result result = AutoPlacementSearch.run(input);

		assertThat(result.generatedCandidates()).isEqualTo(2);
		assertThat(result.rejectedByConstraint()).isEqualTo(1);
		assertThat(result.rankedCandidates()).hasSize(1);
	}

	@Test
	@DisplayName("모든 후보가 Cash Gap 이면 INFEASIBLE 이고 순위 목록은 비어 있다")
	void allCandidatesRejectedYieldsInfeasible() {
		Map<String, List<YearMonth>> ranked = Map.of("card_a", List.of(YearMonth.of(2026, 9)));
		Map<String, List<CardEffectSnapshot>> effects = Map.of("card_a", List.of(oneTimeExpense(9_000_000L)));

		AutoPlacementSearch.Input input = new AutoPlacementSearch.Input(
				List.of(), ranked, effects, baselineInput(Money.of(100_000L)), LATEST_COVERED,
				keepReserve(), flatRevenue(10_000_000L), null, null, Money.of(1_000_000L),
				BigDecimal.ZERO, false, () -> false);

		AutoPlacementSearch.Result result = AutoPlacementSearch.run(input);

		assertThat(result.resultState()).isEqualTo(OptimizationResultState.INFEASIBLE);
		assertThat(result.rankedCandidates()).isEmpty();
	}

	@Test
	@DisplayName("INFEASIBLE 이면 lockedCardConstraints 가 {제약종류}({카드명} {실행월}) 형식으로 카드 오름차순 정렬된다"
			+ " (BE-034 §구현범위 5)")
	void infeasibleResultFormatsLockedCardConstraints() {
		ResolvedCard equipment = new ResolvedCard("card_b_equipment", "장비 구매",
				List.of(oneTimeExpense(1_000_000L)), List.of(YearMonth.of(2026, 11)));
		ResolvedCard staff = new ResolvedCard("card_a_staff", "직원 채용",
				List.of(oneTimeExpense(2_000_000L)), List.of(YearMonth.of(2026, 10)));

		Map<String, List<YearMonth>> ranked = Map.of("card_c", List.of(YearMonth.of(2026, 9)));
		Map<String, List<CardEffectSnapshot>> effects = Map.of("card_c", List.of(oneTimeExpense(9_000_000L)));

		AutoPlacementSearch.Input input = new AutoPlacementSearch.Input(
				List.of(equipment, staff), ranked, effects, baselineInput(Money.of(100_000L)), LATEST_COVERED,
				keepReserve(), flatRevenue(10_000_000L), null, null, Money.of(1_000_000L),
				BigDecimal.ZERO, false, () -> false);

		AutoPlacementSearch.Result result = AutoPlacementSearch.run(input);

		assertThat(result.resultState()).isEqualTo(OptimizationResultState.INFEASIBLE);
		// card_a_staff < card_b_equipment 오름차순 — 잠긴 순서(장비 먼저 입력)와 무관하다.
		assertThat(result.lockedCardConstraints()).containsExactly(
				"FIXED_CARD_DATE(직원 채용 10월)", "FIXED_CARD_DATE(장비 구매 11월)");
	}

	@Test
	@DisplayName("예산이 소진되면 후보가 0건이어도 INFEASIBLE 이 아니라 BEST_SO_FAR 다 — 불가능을 증명하지 못했다")
	void timeBudgetExceededYieldsBestSoFar() {
		Map<String, List<YearMonth>> ranked = Map.of(
				"card_a", List.of(YearMonth.of(2026, 10), YearMonth.of(2026, 11), YearMonth.of(2026, 12)));
		Map<String, List<CardEffectSnapshot>> effects = Map.of("card_a", List.of(oneTimeExpense(1_000_000L)));

		AutoPlacementSearch.Input input = new AutoPlacementSearch.Input(
				List.of(), ranked, effects, baselineInput(Money.of(10_000_000L)), LATEST_COVERED,
				keepReserve(), flatRevenue(10_000_000L), null, null, Money.of(1_000_000L),
				BigDecimal.ZERO, false, () -> true); // 첫 확인부터 예산 소진

		AutoPlacementSearch.Result result = AutoPlacementSearch.run(input);

		assertThat(result.searchComplete()).isFalse();
		assertThat(result.generatedCandidates()).isEqualTo(0);
		assertThat(result.resultState())
				.as("시간이 모자라 못 본 조합에 답이 있을 수 있다 — 불가능이라고 단정하지 않는다")
				.isEqualTo(OptimizationResultState.BEST_SO_FAR);
		assertThat(result.lockedCardConstraints())
				.as("예산 소진에 '이 카드들이 충돌한다'는 원인을 붙이지 않는다(BE-034 conflicts 는 INFEASIBLE 전용)")
				.isEmpty();
	}

	@Test
	@DisplayName("reduced=true 로 완전 탐색을 끝내면 BEST_IN_REDUCED 다 (OPTIMAL 이라 부르지 않는다)")
	void reducedSearchYieldsBestInReduced() {
		Map<String, List<YearMonth>> ranked = Map.of("card_a", List.of(YearMonth.of(2026, 10)));
		Map<String, List<CardEffectSnapshot>> effects = Map.of("card_a", List.of(oneTimeExpense(1_000_000L)));

		AutoPlacementSearch.Input input = new AutoPlacementSearch.Input(
				List.of(), ranked, effects, baselineInput(Money.of(10_000_000L)), LATEST_COVERED,
				keepReserve(), flatRevenue(10_000_000L), null, null, Money.of(1_000_000L),
				BigDecimal.ZERO, true, () -> false);

		AutoPlacementSearch.Result result = AutoPlacementSearch.run(input);

		assertThat(result.resultState()).isEqualTo(OptimizationResultState.BEST_IN_REDUCED);
	}

	private static OperatingPolicy maxRevenue() {
		return new OperatingPolicy(OperatingPolicy.ProfileType.MAX_REVENUE, null,
				"BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908");
	}

	private static Map<YearMonth, Money> flatExpense(long won) {
		Map<YearMonth, Money> map = new java.util.HashMap<>();
		for (int i = 0; i < 12; i++) {
			map.put(BASE_MONTH.plusMonths(i), Money.of(won));
		}
		return map;
	}

	@Test
	@DisplayName("baselineRevenue·baselineOperatingExpense 없이 MAX_REVENUE 를 돌리면 계획 매출을 계산 못해 INFEASIBLE 이다 (OQ-036, 프로덕션 기본 경로)")
	void maxRevenueWithoutBaselinesIsInfeasible() {
		Map<String, List<YearMonth>> ranked = Map.of("card_a", List.of(YearMonth.of(2026, 10)));
		Map<String, List<CardEffectSnapshot>> effects = Map.of("card_a", List.of(oneTimeExpense(1_000_000L)));

		AutoPlacementSearch.Input input = new AutoPlacementSearch.Input(
				List.of(), ranked, effects, baselineInput(Money.of(10_000_000L)), LATEST_COVERED,
				maxRevenue(), null, null, null, Money.ZERO, BigDecimal.ZERO, false, () -> false);

		AutoPlacementSearch.Result result = AutoPlacementSearch.run(input);

		assertThat(result.resultState()).isEqualTo(OptimizationResultState.INFEASIBLE);
		assertThat(result.rankedMaxRevenueCandidates()).isEmpty();
		assertThat(result.rankedCandidates()).isEmpty();
	}

	@Test
	@DisplayName("목업 baselineRevenue 를 주면 MAX_REVENUE 는 계획 매출 합계가 큰 배치를 1등으로 낸다 (테스트 전용 목업)")
	void maxRevenueRanksByPlannedRevenueWithMockBaseline() {
		Map<String, List<YearMonth>> ranked =
				Map.of("card_a", List.of(YearMonth.of(2026, 9), YearMonth.of(2026, 10)));
		Map<String, List<CardEffectSnapshot>> effects = Map.of("card_a", List.of(oneTimeExpense(1_000_000L)));

		AutoPlacementSearch.Input input = new AutoPlacementSearch.Input(
				List.of(), ranked, effects, baselineInput(Money.of(10_000_000L)), LATEST_COVERED,
				maxRevenue(), flatRevenue(10_000_000L), null, flatExpense(3_000_000L), Money.ZERO,
				BigDecimal.ZERO, false, () -> false);

		AutoPlacementSearch.Result result = AutoPlacementSearch.run(input);

		assertThat(result.resultState()).isEqualTo(OptimizationResultState.OPTIMAL);
		assertThat(result.rankedMaxRevenueCandidates()).isNotEmpty();
		assertThat(result.rankedCandidates()).isEmpty(); // KEEP_RESERVE 목록은 비어 있어야 한다
	}

	@Test
	@DisplayName("같은 입력을 두 번 실행하면 완전히 같은 결과가 나온다 (결정론, NFR-002)")
	void isDeterministic() {
		Map<String, List<YearMonth>> ranked = Map.of(
				"card_a", List.of(YearMonth.of(2026, 10), YearMonth.of(2026, 11)),
				"card_b", List.of(YearMonth.of(2026, 12), YearMonth.of(2027, 1)));
		Map<String, List<CardEffectSnapshot>> effects = Map.of(
				"card_a", List.of(oneTimeExpense(500_000L)),
				"card_b", List.of(oneTimeExpense(300_000L)));

		AutoPlacementSearch.Input input = new AutoPlacementSearch.Input(
				List.of(), ranked, effects, baselineInput(Money.of(10_000_000L)), LATEST_COVERED,
				keepReserve(), flatRevenue(10_000_000L), null, null, Money.of(1_000_000L),
				new BigDecimal("0.05"), false, () -> false);

		AutoPlacementSearch.Result first = AutoPlacementSearch.run(input);
		AutoPlacementSearch.Result second = AutoPlacementSearch.run(input);

		assertThat(first).isEqualTo(second);
		assertThat(first.generatedCandidates()).isEqualTo(4);
	}
}
