package com.ssafy.apseogage.simulation.optimization.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.apseogage.simulation.card.domain.CardEffectSnapshot;
import com.ssafy.apseogage.simulation.card.domain.CardSnapshot;
import com.ssafy.apseogage.simulation.engine.domain.Money;
import com.ssafy.apseogage.simulation.engine.domain.MonthlyProjectionInput;
import com.ssafy.apseogage.simulation.engine.domain.OperatingPolicy;
import com.ssafy.apseogage.simulation.optimization.domain.AutoPlacementSearch;
import com.ssafy.apseogage.simulation.optimization.domain.LexicographicRanking.KeepReserveCandidate;
import com.ssafy.apseogage.simulation.optimization.domain.LexicographicRanking.MaxRevenueCandidate;
import com.ssafy.apseogage.simulation.optimization.domain.LexicographicRanking.PlacementAssignment;
import com.ssafy.apseogage.simulation.optimization.domain.OptimizationResultState;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link OptimizationJobExecutor} — CardSnapshot -&gt; AutoPlacementSearch 조립 (BE-033 Spec §구현범위 1). */
class OptimizationJobExecutorTest {
	@Test
	void inactiveCardsCannotChangeSearchWinnerOrReductionSpace() {
		var active = autoPlacedCard("active", 1_000_000L, BASE_MONTH, BASE_MONTH.plusMonths(1));
		var inactiveFixed = fixedCard("inactive-fixed", 20_000_000L, BASE_MONTH).toBuilder().enabled(false).build();
		var inactiveAuto = autoPlacedCard("inactive-auto", 20_000_000L, BASE_MONTH,
				BASE_MONTH.plusMonths(1), BASE_MONTH.plusMonths(2)).toBuilder().enabled(false).build();
		var cards = List.of(active, inactiveFixed, inactiveAuto);
		var reducer = new RecordingReducer(SearchSpaceReducer.Reduction.notApplied());
		var result = OptimizationJobExecutor.runWithReduction(cards, baselineInput(), keepReserve(),
				flatRevenue(10_000_000L), null, BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK,
				reducer, 2, 1, null, null).result();
		assertThat(reducer.called).isFalse();
		assertThat(result.generatedCandidates()).isEqualTo(2);
		assertThat(result.rankedCandidates()).hasSize(2);
		assertThat(result.rankedCandidates().getFirst().minimumCashBuffer()).isEqualTo(Money.of(9_000_000L));
		var winner = OptimizationJobExecutor.evaluateWinner(cards,
				List.of(new PlacementAssignment("active", BASE_MONTH)), baselineInput(), keepReserve(),
				flatRevenue(10_000_000L), null);
		assertThat(winner.monthly().getFirst().endingBalance()).isEqualTo(Money.of(9_000_000L));
	}

	@Test
	void currentMonthCostIsRejectedWhenMidMonthBalanceCannotCoverIt() {
		LocalDate midMonth = BASE.withDayOfMonth(20);
		var baseline = new MonthlyProjectionInput(1L, 1L, midMonth, midMonth,
				Money.of(10_000_000L), Money.of(10_000_000L), Money.ZERO, Money.ZERO,
				Money.ZERO, null, BASE_MONTH.plusMonths(11).atEndOfMonth(), "HIGH", List.of(), List.of());
		var result = OptimizationJobExecutor.run(List.of(autoPlacedCard("cost", 12_000_000L, BASE_MONTH)),
				baseline, keepReserve(), flatRevenue(10_000_000L), null, BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK);
		assertThat(result.resultState()).isEqualTo(OptimizationResultState.INFEASIBLE);
		assertThat(result.rankedCandidates()).isEmpty();
	}

	@Test
	void trackBOnlyReceivesActiveCardMonthsAndScores() {
		var active = autoPlacedCard("active", 1_000_000L, BASE_MONTH, BASE_MONTH.plusMonths(1));
		var inactive = autoPlacedCard("inactive", 1_000_000L, BASE_MONTH).toBuilder().enabled(false).build();
		var received = new ArrayList<SearchSpaceReducer.ReductionRequest>();
		SearchSpaceReducer reducer = (request, listener) -> {
			received.add(request);
			return SearchSpaceReducer.Reduction.notApplied();
		};
		var result = OptimizationJobExecutor.runWithReduction(List.of(active, inactive), baselineInput(), keepReserve(),
				flatRevenue(10_000_000L), null, BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK,
				reducer, 1, 1, null, null).result();
		assertThat(received).singleElement().satisfies(request -> {
			assertThat(request.rankedMonthsByCard()).containsOnlyKeys("active");
			assertThat(request.scoresByCard()).containsOnlyKeys("active");
		});
		assertThat(result.rankedCandidates()).allSatisfy(candidate ->
				assertThat(candidate.minimumCashBuffer()).isEqualTo(Money.of(9_000_000L)));
	}

	@Test
	void fullRunDurationMustFitTheFrozenHorizon() {
		var card = autoPlacedCard("duration", 1_000_000L, BASE_MONTH.plusMonths(11)).toBuilder()
				.runDurationMonths(2).build();
		var result = OptimizationJobExecutor.run(List.of(card), baselineInput(), keepReserve(),
				flatRevenue(10_000_000L), null, BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK);
		assertThat(result.resultState()).isEqualTo(OptimizationResultState.INFEASIBLE);
	}
	@Test
	void noFullRepeatedScheduleWithinAllowedMonthsIsInfeasible() {
		var card = autoPlacedCard("repeat", 1_000_000L, YearMonth.of(2026, 10)).toBuilder()
				.executionMonths(List.of(
						new CardSnapshot.ExecutionMonth(YearMonth.of(2026, 9), "AUTO_PLACED", true, null, null, 0, null),
						new CardSnapshot.ExecutionMonth(YearMonth.of(2026, 11), "AUTO_PLACED", true, null, null, 1, null)))
				.build();
		var result = OptimizationJobExecutor.run(List.of(card), baselineInput(), keepReserve(),
				flatRevenue(10_000_000L), null, BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK);
		assertThat(result.resultState()).isEqualTo(OptimizationResultState.INFEASIBLE);
		assertThat(result.rankedCandidates()).isEmpty();
	}
	@Test
	void repeatedExecutionsAreEvaluatedTogetherAndStayWithinAllowedMonths() {
		var card = autoPlacedCard("repeat", 1_000_000L,
				YearMonth.of(2026, 10), YearMonth.of(2026, 12)).toBuilder()
				.executionMonths(List.of(
						new CardSnapshot.ExecutionMonth(YearMonth.of(2026, 9), "AUTO_PLACED", true, null, null, 0, null),
						new CardSnapshot.ExecutionMonth(YearMonth.of(2026, 11), "AUTO_PLACED", true, null, null, 1, null)))
				.build();
		var result = OptimizationJobExecutor.run(List.of(card), baselineInput(), keepReserve(),
				flatRevenue(10_000_000L), null, BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK);
		assertThat(result.rankedCandidates()).hasSize(1);
		assertThat(result.rankedCandidates().get(0).minimumCashBuffer()).isEqualTo(Money.of(8_000_000L));
		assertThat(result.rankedCandidates().get(0).assignments()).containsExactly(
				new PlacementAssignment("repeat", YearMonth.of(2026, 10)));
	}

	private static final LocalDate BASE = LocalDate.of(2026, 9, 1);
	private static final YearMonth BASE_MONTH = YearMonth.of(2026, 9);
	private static final Clock FIXED_CLOCK =
			Clock.fixed(Instant.parse("2026-09-14T00:00:00Z"), ZoneOffset.UTC);
	private static final Instant FAR_DEADLINE = Instant.parse("2026-09-14T01:00:00Z");

	private static MonthlyProjectionInput baselineInput() {
		return new MonthlyProjectionInput(
				1L, 1L, BASE, BASE, Money.of(10_000_000L), Money.of(10_000_000L), Money.ZERO, Money.ZERO,
				Money.of(1_000_000L), null, BASE_MONTH.plusMonths(11).atEndOfMonth(), "HIGH", List.of(), List.of());
	}

	private static CardEffectSnapshot expense(long amount) {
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

	private static CardSnapshot autoPlacedCard(String id, long amount, YearMonth... allowed) {
		return CardSnapshot.builder()
				.cardId(id)
				.kind("DECISION")
				.actionType("EQUIPMENT")
				.title("card")
				.source("USER_INPUT")
				.locked(false)
				.enabled(true)
				.userConfirmed(true)
				.scheduleMode("AUTO_PLACED")
				.creationMethod("DIRECT")
				.runDurationMonths(1)
				.effects(List.of(expense(amount)))
				.executionMonths(List.of())
				.allowedMonths(List.of(allowed).stream()
						.map(m -> new CardSnapshot.AllowedMonth(m, null))
						.toList())
				.build();
	}

	private static CardSnapshot fixedCard(String id, long amount, YearMonth month) {
		return CardSnapshot.builder()
				.cardId(id)
				.kind("DECISION")
				.actionType("STAFF")
				.title("fixed card")
				.source("USER_INPUT")
				.locked(true)
				.enabled(true)
				.userConfirmed(true)
				.scheduleMode("USER_SELECTED")
				.creationMethod("DIRECT")
				.runDurationMonths(1)
				.effects(List.of(expense(amount)))
				.executionMonths(List.of(
						new CardSnapshot.ExecutionMonth(month, "USER_SELECTED", true, null, null, 0, null)))
				.allowedMonths(List.of())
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
	@DisplayName("AUTO_PLACED 카드 하나를 허용월 후보로 완전 탐색해 결과를 낸다")
	void assemblesAndRunsAutoPlacedCard() {
		List<CardSnapshot> cards =
				List.of(autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10), YearMonth.of(2026, 11)));

		var result = OptimizationJobExecutor.run(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK);

		assertThat(result.resultState()).isEqualTo(OptimizationResultState.OPTIMAL);
		assertThat(result.generatedCandidates()).isEqualTo(2);
		assertThat(result.rankedCandidates()).isNotEmpty();
	}

	@Test
	@DisplayName("잠긴 카드는 조합에 곱해지지 않고(N에 기여 안 함) 모든 후보에 그대로 포함된다")
	void lockedCardDoesNotMultiplySearchSpace() {
		List<CardSnapshot> cards = List.of(
				fixedCard("card_locked", 500_000L, YearMonth.of(2026, 9)),
				autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10), YearMonth.of(2026, 11),
						YearMonth.of(2026, 12)));

		var result = OptimizationJobExecutor.run(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK);

		assertThat(result.generatedCandidates()).isEqualTo(3); // 잠긴 카드는 N에 기여하지 않는다
	}

	@Test
	@DisplayName("모든 카드가 잠겨 있으면(탐색 변수 없음) NoSearchableVariableException 이다")
	void throwsWhenNoSearchableVariable() {
		List<CardSnapshot> cards = List.of(fixedCard("card_locked", 500_000L, YearMonth.of(2026, 9)));

		assertThatThrownBy(() -> OptimizationJobExecutor.run(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK))
				.isInstanceOf(OptimizationJobExecutor.NoSearchableVariableException.class);
	}

	@Test
	@DisplayName("같은 입력을 두 번 실행하면 완전히 같은 결과가 나온다 (결정론, NFR-002)")
	void isDeterministic() {
		List<CardSnapshot> cards = List.of(
				autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10), YearMonth.of(2026, 11)),
				autoPlacedCard("card_b", 500_000L, YearMonth.of(2026, 12), YearMonth.of(2027, 1)));

		var first = OptimizationJobExecutor.run(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				new BigDecimal("0.05"), FAR_DEADLINE, FIXED_CLOCK);
		var second = OptimizationJobExecutor.run(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				new BigDecimal("0.05"), FAR_DEADLINE, FIXED_CLOCK);

		assertThat(first).isEqualTo(second);
	}

	// ── AI-003 Track B 축소 연동 (Spec 2026-09-14-ai003-track-b-search-reduction §구현범위 10) ──

	@Test
	@DisplayName("reducer가 null이면 축소를 시도하지 않고 Track A와 같은 결과를 낸다(회귀 없음)")
	void runWithReductionMatchesPlainRunWhenReducerIsNull() {
		List<CardSnapshot> cards = List.of(
				autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10), YearMonth.of(2026, 11)));

		var plain = OptimizationJobExecutor.run(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK);
		var withReduction = OptimizationJobExecutor.runWithReduction(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK, null, 200, 20, null, null);

		assertThat(withReduction.result()).isEqualTo(plain);
		assertThat(withReduction.reductionRounds()).isZero();
	}

	// ── AI-012 단계 전이 (Spec 2026-09-15-ai012-reduction-progress-streaming §구현범위 7, REVIEW HIGH-1) ──

	@Test
	@DisplayName("축소를 타면 REDUCING 신호 뒤에 탐색 시작 신호가 온다 — 축소 단계에 머물지 않는다")
	void emitsReductionSignalsThenSearchSignal() {
		List<CardSnapshot> cards = List.of(
				autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10), YearMonth.of(2026, 11),
						YearMonth.of(2026, 12)));
		var reduced = new SearchSpaceReducer.Reduction(
				Map.of("card_a", List.of(YearMonth.of(2026, 10))), 1, true);
		var listener = new RecordingListener();

		OptimizationJobExecutor.runWithReduction(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK, new RecordingReducer(reduced), 1, 1, null,
				listener);

		// 마지막이 반드시 "search" 다 — 이게 빠지면 호출자가 phase 를 CALCULATING 으로
		// 되돌리지 못해 전수 탐색 내내 REDUCING 3/3 (진행률 100%)이 떠 있는다.
		assertThat(listener.signals).containsExactly("started:3", "round:1/3", "search");
	}

	@Test
	@DisplayName("reducer가 없으면 REDUCING 없이 탐색 시작 신호만 온다")
	void emitsOnlySearchSignalWhenReducerIsNull() {
		List<CardSnapshot> cards = List.of(
				autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10), YearMonth.of(2026, 11)));
		var listener = new RecordingListener();

		OptimizationJobExecutor.runWithReduction(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK, null, 200, 20, null, listener);

		assertThat(listener.signals).containsExactly("search");
	}

	@Test
	@DisplayName("N<=nTarget이라 축소를 건너뛰어도 탐색 시작 신호는 온다 — 단계가 준비에 멈추지 않는다")
	void emitsSearchSignalEvenWhenReductionIsSkipped() {
		List<CardSnapshot> cards = List.of(
				autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10), YearMonth.of(2026, 11)));
		var listener = new RecordingListener();

		OptimizationJobExecutor.runWithReduction(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK,
				new RecordingReducer(SearchSpaceReducer.Reduction.notApplied()), 200, 20, null, listener);

		assertThat(listener.signals).containsExactly("search");
	}

	@Test
	@DisplayName("N<=nTarget이면 reducer가 있어도 부르지 않는다 — 줄일 필요가 없다")
	void doesNotCallReducerWhenAlreadyUnderTarget() {
		List<CardSnapshot> cards = List.of(
				autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10), YearMonth.of(2026, 11)));
		var reducer = new RecordingReducer(SearchSpaceReducer.Reduction.notApplied());

		var result = OptimizationJobExecutor.runWithReduction(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK, reducer, 200, 20, null, null);

		assertThat(reducer.called).isFalse();
		assertThat(result.reductionRounds()).isZero();
	}

	@Test
	@DisplayName("축소가 적용되면 BEST_IN_REDUCED이고 reductionRounds가 전달된다(FR-AI-009)")
	void appliesReductionAndMarksBestInReduced() {
		List<CardSnapshot> cards = List.of(
				autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10), YearMonth.of(2026, 11),
						YearMonth.of(2026, 12)));
		// N=3인데 nTarget=1로 낮춰 reducer를 강제로 타게 한다. reducer는 2026-10만 남긴다.
		var reduced = new SearchSpaceReducer.Reduction(
				Map.of("card_a", List.of(YearMonth.of(2026, 10))), 2, true);
		var reducer = new RecordingReducer(reduced);

		var result = OptimizationJobExecutor.runWithReduction(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK, reducer, 1, 1, null, null);

		assertThat(reducer.called).isTrue();
		assertThat(result.reductionRounds()).isEqualTo(2);
		assertThat(result.result().resultState()).isEqualTo(OptimizationResultState.BEST_IN_REDUCED);
		assertThat(result.result().generatedCandidates()).isEqualTo(1); // 축소된 공간(1개월)만 열거
	}

	@Test
	@DisplayName("reducer가 적용을 거부하면(fail-closed) 원본 공간을 그대로 전수 탐색한다")
	void fallsBackToTrackAWhenReducerDoesNotApply() {
		List<CardSnapshot> cards = List.of(
				autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10), YearMonth.of(2026, 11),
						YearMonth.of(2026, 12)));
		var reducer = new RecordingReducer(SearchSpaceReducer.Reduction.notApplied());

		var result = OptimizationJobExecutor.runWithReduction(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK, reducer, 1, 1, null, null);

		assertThat(reducer.called).isTrue();
		assertThat(result.reductionRounds()).isZero();
		assertThat(result.result().resultState()).isEqualTo(OptimizationResultState.OPTIMAL);
		assertThat(result.result().generatedCandidates()).isEqualTo(3); // 원본 공간 그대로
	}

	// ── BE-035 §구현범위 2·3·4: selectForPersistence — 추천안 선정·유사 후보 표시·선정 근거 ──

	private static PlacementAssignment cardAAssignment(int month) {
		return new PlacementAssignment("card_a", YearMonth.of(2026, month));
	}

	@Test
	@DisplayName("같은 관점 안에서 순위 기준 튜플이 상위 후보와 같으면 is_duplicate=true이고 "
			+ "GoalEvaluation을 계산하지 않는다")
	void marksIntraPerspectiveDuplicatesAndSkipsTheirEvaluation() {
		List<CardSnapshot> cards =
				List.of(autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10)));

		KeepReserveCandidate c1 = new KeepReserveCandidate(
				"c1", Money.of(100_000L), 1, Money.of(500_000L), List.of(cardAAssignment(10)));
		KeepReserveCandidate c2 = new KeepReserveCandidate( // c1과 튜플이 완전히 같다 — 중복
				"c2", Money.of(100_000L), 1, Money.of(500_000L), List.of(cardAAssignment(10)));
		KeepReserveCandidate c3 = new KeepReserveCandidate( // 튜플이 다르다 — 중복 아님
				"c3", Money.of(200_000L), 2, Money.of(300_000L), List.of(cardAAssignment(10)));
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.OPTIMAL, 3, 3, 0, List.of(c1, c2, c3), List.of(), true, List.of());

		var rows = OptimizationJobExecutor.selectForPersistence(
				cards, result, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null);

		assertThat(rows).hasSize(3);
		var row1 = rows.get(0);
		var row2 = rows.get(1);
		var row3 = rows.get(2);
		assertThat(row1.candidateId()).isEqualTo("c1");
		assertThat(row1.selected()).isTrue();
		assertThat(row1.isDuplicate()).isFalse();
		assertThat(row1.goalEvaluation()).as("추천안은 반드시 평가된다").isNotNull();

		assertThat(row2.candidateId()).isEqualTo("c2");
		assertThat(row2.selected()).isFalse();
		assertThat(row2.isDuplicate()).isTrue();
		assertThat(row2.goalEvaluation()).as("중복 후보는 평가하지 않는다(OQ-049 D1)").isNull();

		assertThat(row3.candidateId()).isEqualTo("c3");
		assertThat(row3.isDuplicate()).isFalse();
		assertThat(row3.goalEvaluation()).as("중복이 아닌 개선안 후보는 평가된다").isNotNull();
	}

	@Test
	@DisplayName("두 관점의 1등이 같은 배치면 KEEP_RESERVE만 추천안으로 남고 "
			+ "MAX_REVENUE는 중복으로 표시된다 (FR-OPT-008)")
	void mergesDuplicateAcrossProfiles() {
		List<CardSnapshot> cards =
				List.of(autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10)));

		KeepReserveCandidate keep = new KeepReserveCandidate(
				"same", Money.of(100_000L), 1, Money.of(500_000L), List.of(cardAAssignment(10)));
		MaxRevenueCandidate revenue = new MaxRevenueCandidate(
				"same", Money.of(120_000_000L), Money.of(20_000_000L), Money.of(500_000L),
				List.of(cardAAssignment(10)));
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.OPTIMAL, 1, 1, 0, List.of(keep), List.of(revenue), true, List.of());

		var rows = OptimizationJobExecutor.selectForPersistence(
				cards, result, baselineInput(), keepReserve(), flatRevenue(10_000_000L), flatExpense(3_000_000L));

		assertThat(rows).hasSize(2);
		var keepRow = rows.stream().filter(r -> "KEEP_RESERVE".equals(r.perspective())).findFirst().orElseThrow();
		var revenueRow = rows.stream().filter(r -> "MAX_REVENUE".equals(r.perspective())).findFirst().orElseThrow();

		assertThat(keepRow.selected()).isTrue();
		assertThat(keepRow.duplicateAcrossProfiles()).isTrue();
		assertThat(keepRow.isDuplicate()).isFalse();

		assertThat(revenueRow.selected()).isFalse();
		assertThat(revenueRow.isDuplicate()).isTrue();
		assertThat(revenueRow.duplicateAcrossProfiles()).isTrue();
		assertThat(revenueRow.selectionReason()).isEqualTo("두 운영 유형의 1등이 같은 배치");
	}

	@Test
	@DisplayName("MAX_REVENUE 축은 실행 정책이 KEEP_RESERVE여도 분모만 있으면 함께 채워진다 (보너스 관점)")
	void collectsMaxRevenueBonusPerspectiveUnderKeepReservePolicy() {
		List<CardSnapshot> cards = List.of(
				autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10), YearMonth.of(2026, 11)));

		var result = OptimizationJobExecutor.run(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), flatExpense(3_000_000L),
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK);

		assertThat(result.rankedCandidates()).as("실행 정책 자신의 관점").isNotEmpty();
		assertThat(result.rankedMaxRevenueCandidates())
				.as("baselineRevenue·baselineOperatingExpense 가 있으면 정책과 무관하게 채워진다")
				.isNotEmpty();
	}

	@Test
	@DisplayName("실행 정책이 MAX_REVENUE면 KEEP_RESERVE 축은 채워지지 않는다 — reserveRatio 를 모른다")
	void neverCollectsKeepReserveUnderMaxRevenuePolicy() {
		List<CardSnapshot> cards = List.of(
				autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10), YearMonth.of(2026, 11)));
		var maxRevenue = new OperatingPolicy(OperatingPolicy.ProfileType.MAX_REVENUE, null,
				"BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908");

		var result = OptimizationJobExecutor.run(
				cards, baselineInput(), maxRevenue, flatRevenue(10_000_000L), flatExpense(3_000_000L),
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK);

		assertThat(result.rankedMaxRevenueCandidates()).isNotEmpty();
		assertThat(result.rankedCandidates())
				.as("MAX_REVENUE 정책에는 KEEP_RESERVE 의 reserveRatio 가 저장돼 있지 않다")
				.isEmpty();
	}

	private static Map<YearMonth, Money> flatExpense(long won) {
		Map<YearMonth, Money> map = new java.util.HashMap<>();
		for (int i = 0; i < 12; i++) {
			map.put(BASE_MONTH.plusMonths(i), Money.of(won));
		}
		return map;
	}

	/** 호출 여부·인자를 기록하고 미리 정한 {@link SearchSpaceReducer.Reduction}을 돌려준다. */
	private static final class RecordingReducer implements SearchSpaceReducer {
		private final Reduction toReturn;
		boolean called;

		RecordingReducer(Reduction toReturn) {
			this.toReturn = toReturn;
		}

		@Override
		public Reduction reduce(ReductionRequest request, RoundProgressListener progressListener) {
			called = true;
			// 실제 어댑터(AiServiceSearchSpaceReducer)와 같은 순서로 알린다 — 시작 신호를
			// 내는 것은 라운드 상한을 아는 리듀서 쪽 책임이다(AI-012).
			progressListener.onReductionStarted(3);
			progressListener.onRoundCompleted(1, 3, 2);
			return toReturn;
		}
	}

	/** 리스너가 받은 신호를 순서대로 기록한다(AI-012 단계 전이 회귀). */
	private static final class RecordingListener implements SearchSpaceReducer.RoundProgressListener {
		final List<String> signals = new ArrayList<>();

		@Override
		public void onReductionStarted(int totalRounds) {
			signals.add("started:" + totalRounds);
		}

		@Override
		public void onRoundCompleted(int round, int totalRounds, long remainingN) {
			signals.add("round:" + round + "/" + totalRounds);
		}

		@Override
		public void onSearchStarted() {
			signals.add("search");
		}
	}
}
