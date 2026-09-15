package com.ssafy.apseogage.simulation.optimization.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.apseogage.simulation.card.domain.CardEffectSnapshot;
import com.ssafy.apseogage.simulation.card.domain.CardSnapshot;
import com.ssafy.apseogage.simulation.engine.domain.Money;
import com.ssafy.apseogage.simulation.engine.domain.MonthlyProjectionInput;
import com.ssafy.apseogage.simulation.engine.domain.OperatingPolicy;
import com.ssafy.apseogage.simulation.optimization.domain.OptimizationResultState;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link OptimizationJobExecutor} — CardSnapshot -&gt; AutoPlacementSearch 조립 (BE-033 Spec §구현범위 1). */
class OptimizationJobExecutorTest {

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
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK, null, 200, 20, null);

		assertThat(withReduction.result()).isEqualTo(plain);
		assertThat(withReduction.reductionRounds()).isZero();
	}

	@Test
	@DisplayName("N<=nTarget이면 reducer가 있어도 부르지 않는다 — 줄일 필요가 없다")
	void doesNotCallReducerWhenAlreadyUnderTarget() {
		List<CardSnapshot> cards = List.of(
				autoPlacedCard("card_a", 1_000_000L, YearMonth.of(2026, 10), YearMonth.of(2026, 11)));
		var reducer = new RecordingReducer(SearchSpaceReducer.Reduction.notApplied());

		var result = OptimizationJobExecutor.runWithReduction(
				cards, baselineInput(), keepReserve(), flatRevenue(10_000_000L), null,
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK, reducer, 200, 20, null);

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
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK, reducer, 1, 1, null);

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
				BigDecimal.ZERO, FAR_DEADLINE, FIXED_CLOCK, reducer, 1, 1, null);

		assertThat(reducer.called).isTrue();
		assertThat(result.reductionRounds()).isZero();
		assertThat(result.result().resultState()).isEqualTo(OptimizationResultState.OPTIMAL);
		assertThat(result.result().generatedCandidates()).isEqualTo(3); // 원본 공간 그대로
	}

	/** 호출 여부·인자를 기록하고 미리 정한 {@link SearchSpaceReducer.Reduction}을 돌려준다. */
	private static final class RecordingReducer implements SearchSpaceReducer {
		private final Reduction toReturn;
		boolean called;

		RecordingReducer(Reduction toReturn) {
			this.toReturn = toReturn;
		}

		@Override
		public Reduction reduce(ReductionRequest request) {
			called = true;
			return toReturn;
		}
	}
}
