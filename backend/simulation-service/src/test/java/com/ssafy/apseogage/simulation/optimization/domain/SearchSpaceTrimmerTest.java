package com.ssafy.apseogage.simulation.optimization.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.simulation.engine.domain.CashflowEntry;
import com.ssafy.apseogage.simulation.engine.domain.Money;
import com.ssafy.apseogage.simulation.engine.domain.MonthlyProjectionInput;
import com.ssafy.apseogage.simulation.engine.domain.OperatingPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@link SearchSpaceTrimmer} — 결정론적 Backend 탐색공간 축소
 * (Spec 2026-09-18-optimization-search-capacity §6).
 *
 * <p>점수는 {@link CardMonthScorer}가 실제 엔진으로 내므로, 여기서는 <b>카드 대신 현금흐름
 * entry 를 직접 만들어</b> 원하는 미달 구조를 세운다. 기준선은 매달 1,000만 매출 · 개시 잔액
 * 1,000만이고, 지키기형 목표선은 매출의 10%(=100만)다 — 지출을 그보다 크게 넣으면 그 달에
 * 목표 미달이 잡힌다.
 */
class SearchSpaceTrimmerTest {

	private static final LocalDate BASE = LocalDate.of(2026, 9, 1);
	private static final YearMonth BASE_MONTH = YearMonth.of(2026, 9);
	private static final YearMonth LATEST_COVERED = BASE_MONTH.plusMonths(11);

	private static final YearMonth OCT = YearMonth.of(2026, 10);
	private static final YearMonth NOV = YearMonth.of(2026, 11);
	private static final YearMonth DEC = YearMonth.of(2026, 12);

	// ── ② 쌍별 충돌표 ───────────────────────────────────────────────────────

	@Test
	@DisplayName("같은 달 두 카드의 충돌은 '같이 놓은 미달 − 각자 단독 미달' 과 일치한다")
	void conflictIsPairMinusEachAlone() {
		Fixture f = new Fixture();
		f.card("card_a", Map.of(DEC, 6_000_000L));
		f.card("card_b", Map.of(DEC, 6_000_000L));

		var table = SearchSpaceTrimmer.conflictTable(f.alive(), f.input(100));
		long conflict = table.get(DEC).get("card_a").get("card_b");

		long alone = f.riskOf(List.of(entry(DEC, 6_000_000L)));
		long together = f.riskOf(List.of(entry(DEC, 6_000_000L), entry(DEC, 6_000_000L)));
		assertThat(conflict).isEqualTo(together - alone - alone);
		assertThat(conflict)
				.as("혼자서는 감당되는 지출도 둘이 겹치면 미달을 만든다 — 그게 충돌이다")
				.isPositive();
	}

	@Test
	@DisplayName("충돌표는 대칭이다 — 어느 쪽에서 조회해도 같은 값이다")
	void conflictIsSymmetric() {
		Fixture f = new Fixture();
		f.card("card_a", Map.of(DEC, 6_000_000L));
		f.card("card_b", Map.of(DEC, 7_000_000L));

		var table = SearchSpaceTrimmer.conflictTable(f.alive(), f.input(100));

		assertThat(table.get(DEC).get("card_a").get("card_b"))
				.isEqualTo(table.get(DEC).get("card_b").get("card_a"));
	}

	@Test
	@DisplayName("서로 다른 달에 있는 두 카드는 충돌하지 않는다 — 현금이 겹치지 않는다")
	void differentMonthsDoNotConflict() {
		Fixture f = new Fixture();
		f.card("card_a", Map.of(OCT, 6_000_000L));
		f.card("card_b", Map.of(DEC, 6_000_000L));

		var table = SearchSpaceTrimmer.conflictTable(f.alive(), f.input(100));

		assertThat(table)
				.as("한 달에 카드가 하나뿐이면 그 달에는 쌍 자체가 없다")
				.isEmpty();
	}

	// ── ① 등급 ─────────────────────────────────────────────────────────────

	@Test
	@DisplayName("A등급이 있으면 B등급(Cash Gap 나는 달)을 뺀다")
	void dropsGradeBWhenGradeAExists() {
		Fixture f = new Fixture();
		// 12월에 개시 잔액(1,000만)을 훌쩍 넘는 지출 — 그 달 잔액이 음수가 되어 Cash Gap 이다.
		f.card("card_a", Map.of(OCT, 500_000L, DEC, 90_000_000L));

		var result = SearchSpaceTrimmer.trim(f.input(1));

		assertThat(result.monthsByCard().get("card_a")).containsExactly(OCT);
		assertThat(result.removedSlots()).isEqualTo(1);
	}

	/**
	 * <b>이 테스트가 "기간 넘치는 달을 막지 않는다"를 고정한다.</b> 지금이 1월이고 "광고 3개월
	 * 집행" 카드를 12월에 놓으면 효과가 계산 기간 밖으로 나간다. 그렇다고 12월을 후보에서
	 * 지우면 그 카드를 놓을 데가 없어진다 — 대안이 있을 때만 뺀다.
	 */
	@Test
	@DisplayName("A등급이 하나도 없으면 B등급을 그대로 둔다 — 놓을 데가 없어지면 안 된다")
	void keepsGradeBWhenNoGradeAExists() {
		Fixture f = new Fixture();
		f.card("card_a", Map.of(OCT, 90_000_000L, DEC, 95_000_000L)); // 둘 다 Cash Gap
		f.unresolved("card_a", DEC); // 게다가 12월은 전개도 온전하지 않다(기간 밖)

		var result = SearchSpaceTrimmer.trim(f.input(2));

		assertThat(result.monthsByCard().get("card_a"))
				.as("전부 나쁜 달이어도 후보를 통째로 비우지 않는다")
				.containsExactlyInAnyOrder(OCT, DEC);
		assertThat(result.removedSlots()).isZero();
	}

	// ── ③ 그리디 ───────────────────────────────────────────────────────────

	@Test
	@DisplayName("카드당 마지막 1개는 빼지 않는다 — 목표에 못 미쳐도 멈춘다")
	void neverRemovesTheLastMonthOfACard() {
		Fixture f = new Fixture();
		f.card("card_a", Map.of(OCT, 500_000L, DEC, 600_000L));
		f.card("card_b", Map.of(OCT, 500_000L, DEC, 600_000L));

		// 목표 0 — 아무리 빼도 닿을 수 없다. 카드당 1개씩 남고 N=1 에서 멈춰야 한다.
		var result = SearchSpaceTrimmer.trim(f.input(0));

		assertThat(result.monthsByCard().get("card_a")).hasSize(1);
		assertThat(result.monthsByCard().get("card_b")).hasSize(1);
		assertThat(result.removedSlots()).isEqualTo(2);
		assertThat(result.reachedTarget())
				.as("목표에 못 닿았음을 사실대로 알린다 — 호출자는 그래도 거절하지 않는다")
				.isFalse();
	}

	@Test
	@DisplayName("목표에 닿으면 즉시 멈춘다 — 필요 이상으로 자르지 않는다")
	void stopsAsSoonAsTargetIsReached() {
		Fixture f = new Fixture();
		f.card("card_a", Map.of(OCT, 500_000L, NOV, 550_000L, DEC, 600_000L));
		f.card("card_b", Map.of(OCT, 500_000L, NOV, 550_000L, DEC, 600_000L));

		var result = SearchSpaceTrimmer.trim(f.input(4)); // 3×3=9 → 목표 4 이하

		long n = (long) result.monthsByCard().get("card_a").size()
				* result.monthsByCard().get("card_b").size();
		assertThat(n).isLessThanOrEqualTo(4);
		assertThat(result.removedSlots())
				.as("9 → 6 → 3. 두 번 빼면 목표 아래라 세 번째는 안 뺀다")
				.isEqualTo(2);
		assertThat(result.reachedTarget()).isTrue();
	}

	@Test
	@DisplayName("n-floor 밑으로는 줄이지 않는다 — 목표가 그보다 낮아도")
	void neverTrimsBelowFloor() {
		Fixture f = new Fixture();
		f.card("card_a", Map.of(OCT, 500_000L, NOV, 550_000L, DEC, 600_000L));
		f.card("card_b", Map.of(OCT, 500_000L, NOV, 550_000L, DEC, 600_000L));

		var result = SearchSpaceTrimmer.trim(f.input(1, 9)); // 목표 1, 하한 9 — 9 에서 멈춘다

		assertThat(result.removedSlots()).isZero();
		assertThat(result.reachedTarget()).isFalse();
	}

	@Test
	@DisplayName("같은 입력을 두 번 줄이면 완전히 같은 결과가 나온다 (NFR-002)")
	void isDeterministic() {
		var first = SearchSpaceTrimmer.trim(crowdedDecember().input(8));
		var second = SearchSpaceTrimmer.trim(crowdedDecember().input(8));

		assertThat(second.monthsByCard()).isEqualTo(first.monthsByCard());
		assertThat(second.removedSlots()).isEqualTo(first.removedSlots());
	}

	@Test
	@DisplayName("줄인 뒤에도 카드 순서가 유지된다 — 열거 순서가 흔들리면 결정론이 깨진다")
	void preservesCardOrder() {
		var result = SearchSpaceTrimmer.trim(crowdedDecember().input(8));

		assertThat(result.monthsByCard().keySet())
				.as("입력 순서 그대로여야 한다 — 사전순이 아니다. Map.copyOf 를 쓰면 해시 순서가 되어 깨진다")
				.containsExactly("card_interior", "card_staff", "card_ad");
	}

	/**
	 * <b>"12월밖에 없는 인테리어" 시나리오.</b> 제일 큰 지출인데 놓을 데가 12월뿐이라 못 뺀다.
	 * 그러면 12월은 어떤 조합에서도 인테리어가 차지하므로, 다른 카드들의 12월 슬롯은 혼잡
	 * 기여가 커져 먼저 밀려나야 한다 — 움직일 수 없는 카드를 중심으로 나머지가 비켜 준다.
	 */
	@Test
	@DisplayName("못 움직이는 카드는 자리를 지키고 움직일 수 있는 카드가 그 달을 비운다")
	void immovableCardKeepsItsMonthAndOthersMoveAway() {
		Fixture f = new Fixture();
		f.card("card_interior", Map.of(DEC, 8_000_000L)); // 12월 고정, 덩치 제일 큼
		f.card("card_staff", Map.of(OCT, 3_000_000L, DEC, 3_000_000L));
		f.card("card_ad", Map.of(NOV, 2_000_000L, DEC, 2_000_000L));

		var result = SearchSpaceTrimmer.trim(f.input(1));

		assertThat(result.monthsByCard().get("card_interior")).containsExactly(DEC);
		assertThat(result.monthsByCard().get("card_staff")).containsExactly(OCT);
		assertThat(result.monthsByCard().get("card_ad")).containsExactly(NOV);
	}

	private static Fixture crowdedDecember() {
		Fixture f = new Fixture();
		f.card("card_interior", Map.of(OCT, 8_000_000L, DEC, 8_000_000L));
		f.card("card_staff", Map.of(OCT, 3_000_000L, NOV, 3_000_000L, DEC, 3_000_000L));
		f.card("card_ad", Map.of(NOV, 2_000_000L, DEC, 2_000_000L));
		return f;
	}

	// ── fixture ────────────────────────────────────────────────────────────

	private static CashflowEntry entry(YearMonth month, long outflow) {
		return new CashflowEntry(month.atDay(15), Money.of(-outflow), CashflowEntry.Origin.SCENARIO);
	}

	/**
	 * 카드마다 (월 → 그 달 지출액)을 주면 전개 결과·단독 점수를 실제 {@link CardMonthScorer}로
	 * 만들어 {@link SearchSpaceTrimmer.Input}을 조립한다. 카드 추가 순서가 그대로 열거 순서다.
	 */
	private static final class Fixture {

		private final Map<String, List<YearMonth>> months = new LinkedHashMap<>();
		private final Map<String, Map<YearMonth, List<CashflowEntry>>> entries = new LinkedHashMap<>();
		private final Map<String, Map<YearMonth, CardMonthScore>> scores = new LinkedHashMap<>();
		private final Map<String, Set<YearMonth>> unresolved = new LinkedHashMap<>();

		void card(String cardId, Map<YearMonth, Long> outflowByMonth) {
			List<YearMonth> ordered = new ArrayList<>(outflowByMonth.keySet());
			ordered.sort(null);
			Map<YearMonth, List<CashflowEntry>> byMonth = new LinkedHashMap<>();
			Map<YearMonth, CardMonthScore> scoreByMonth = new LinkedHashMap<>();
			List<YearMonth> ranked = new ArrayList<>();
			for (YearMonth month : ordered) {
				List<CashflowEntry> cashflows = List.of(entry(month, outflowByMonth.get(month)));
				byMonth.put(month, cashflows);
				scoreByMonth.put(month, score(cashflows));
				ranked.add(month);
			}
			// rankMonths 와 같은 순서로 정렬한다 — Cash Gap 없는 달 먼저, 그다음 미달 적은 순.
			ranked.sort((a, b) -> {
				CardMonthScore sa = scoreByMonth.get(a);
				CardMonthScore sb = scoreByMonth.get(b);
				int byGap = Boolean.compare(sa.hasCashGap(), sb.hasCashGap());
				if (byGap != 0) {
					return byGap;
				}
				int byRisk = Long.compare(risk(sa), risk(sb));
				return byRisk != 0 ? byRisk : a.compareTo(b);
			});
			months.put(cardId, ranked);
			entries.put(cardId, byMonth);
			scores.put(cardId, scoreByMonth);
			unresolved.put(cardId, new LinkedHashSet<>());
		}

		void unresolved(String cardId, YearMonth month) {
			unresolved.get(cardId).add(month);
		}

		Map<String, List<YearMonth>> alive() {
			Map<String, List<YearMonth>> copy = new LinkedHashMap<>();
			months.forEach((k, v) -> copy.put(k, new ArrayList<>(v)));
			return copy;
		}

		SearchSpaceTrimmer.Input input(long targetN) {
			return input(targetN, 0);
		}

		SearchSpaceTrimmer.Input input(long targetN, long floorN) {
			return new SearchSpaceTrimmer.Input(alive(), scores, unresolved, entries,
					baselineInput(), keepReserve(), flatRevenue(), null, Money.ZERO, targetN, floorN);
		}

		long riskOf(List<CashflowEntry> cashflows) {
			return risk(score(cashflows));
		}

		private static CardMonthScore score(List<CashflowEntry> cashflows) {
			return CardMonthScorer.score(baselineInput(), cashflows, keepReserve(), flatRevenue(), null, Money.ZERO);
		}

		/** {@code SearchSpaceTrimmer.riskAmount} 와 같은 규칙 — 여기서도 원 단위 하나로 본다. */
		private static long risk(CardMonthScore score) {
			if (score.evaluable() && score.shortfallTotal() != null) {
				return score.shortfallTotal().won();
			}
			Money buffer = score.minimumCashBuffer();
			return buffer != null && buffer.isNegative() ? -buffer.won() : 0L;
		}
	}

	private static MonthlyProjectionInput baselineInput() {
		return new MonthlyProjectionInput(
				1L, 1L, BASE, BASE, Money.of(10_000_000L), Money.of(10_000_000L), Money.ZERO, Money.ZERO,
				Money.of(500_000L), null, LATEST_COVERED.atEndOfMonth(), "HIGH", List.of(), List.of());
	}

	private static OperatingPolicy keepReserve() {
		return new OperatingPolicy(OperatingPolicy.ProfileType.KEEP_RESERVE, new BigDecimal("0.10"),
				"BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908");
	}

	private static List<Money> flatRevenue() {
		List<Money> revenue = new ArrayList<>(12);
		for (int i = 0; i < 12; i++) {
			revenue.add(Money.of(10_000_000L));
		}
		return revenue;
	}
}
