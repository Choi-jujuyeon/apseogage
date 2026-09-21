package com.ssafy.apseogage.simulation.optimization.domain;

import com.ssafy.apseogage.simulation.engine.domain.CashflowEntry;
import com.ssafy.apseogage.simulation.engine.domain.Money;
import com.ssafy.apseogage.simulation.engine.domain.MonthlyProjectionInput;
import com.ssafy.apseogage.simulation.engine.domain.OperatingPolicy;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 탐색공간을 {@code targetN} 이하로 줄인다 — <b>결정론적 Backend 계산이다. AI 를 부르지 않는다</b>
 * (Spec 2026-09-18-optimization-search-capacity §6).
 *
 * <p><b>왜 AI 가 아닌가.</b> 2026-09-18 실측(gpt-4o-mini)에서 1.5조 조합이 2라운드 18.2초에
 * 20% 만 줄어 목표에 닿지 못했고, 같은 입력 재실행 편차가 약 1만 배였다. 조합 수는 카드별
 * 후보 수의 <b>곱</b>인데 모델이 곱셈 결과를 틀린다 — 카드당 개수를 Backend 가 지정해 주면
 * 맞히지만, 그러면 남는 일은 "그 개수만큼 점수 상위를 고르기" 뿐이라 정렬이다. 축소는
 * "어느 달을 남기면 조합 수가 목표 이하가 되는가"라는 숫자 판정이므로 제1원칙상 Backend 다.
 *
 * <p>세 단계다.
 *
 * <pre>
 * ① 등급     A등급(기간 안에 온전히 들어가고 Cash Gap 없음)이 하나라도 있으면 B등급을 뺀다.
 *            하나도 없으면 B등급을 그대로 둔다 — 놓을 데가 없어지면 안 된다.
 * ② 충돌표   같은 달에 두 카드를 함께 놓고 돌려, 단독 대비 얼마나 나빠지는지 미리 잰다.
 * ③ 그리디   N 이 목표를 넘는 동안 "혼잡 기여 − 밀려날 때 손해"가 가장 큰 슬롯을 하나씩 뺀다.
 * </pre>
 *
 * <p><b>①이 "기간을 넘치는 달을 막는다"가 아니다.</b> 지금이 1월이고 "광고 3개월 집행 +
 * 2개월 뒤 매출 효과" 카드를 12월에 놓으면 효과가 계산 기간 밖으로 나간다
 * ({@link CardEffectExpander} 가 그 효과를 unresolved 로 뺀다). 그렇다고 12월을 후보에서
 * 지우면 안 된다 — 넣을 수 있어야 한다. 대안(A등급)이 있을 때만 뺀다.
 *
 * <p><b>왜 한 번 뺄 때마다 다시 고르나.</b> 인테리어를 12월에서 빼면 12월이 덜 붐빈다. 남은
 * 카드들의 "혼잡 기여"가 그만큼 줄어 다른 달이 1순위가 될 수 있다. 정적 배분(카드당 남길
 * 개수를 미리 역산)은 "모든 카드를 비슷하게 남긴다"는 근거 없는 균등 가정이 들어간다 —
 * 그리디에는 그 가정이 없고 데이터가 개수를 정한다.
 *
 * <p><b>충돌표는 한 번만 만든다.</b> {@code conflict(A@m, B@m)} 은 그 두 슬롯만의 성질이라
 * 다른 슬롯을 빼도 값이 변하지 않는다. 변하는 것은 "그 달에 아직 누가 남아 있나"뿐이고,
 * 그건 매 반복 합을 다시 내며 반영한다.
 */
public final class SearchSpaceTrimmer {

	private SearchSpaceTrimmer() {
	}

	/**
	 * @param rankedMonthsByCard 카드별 후보월. <b>좋은 달이 앞</b>이어야 한다
	 *     ({@code OptimizationJobExecutor.rankMonths} 의 출력)
	 * @param scoresByCard {@code rankedMonthsByCard} 와 같은 키 집합의 (월 → 단독 점수)
	 * @param unresolvedMonthsByCard 전개가 온전하지 않은 월 — 기간 밖으로 나가거나 분모가 없다.
	 *     ①의 B등급 판정에 쓴다
	 * @param entriesByCardMonth (카드, 월) 단독 배치의 전개 결과. ②가 두 카드 것을 합쳐 다시 잰다
	 * @param baselineInput 잠금·{@code USER_SELECTED} 카드의 고정 효과가 이미 반영된 12개월 입력
	 * @param baselineNetCashflow V7 목표선의 분모(음수 가능). 없으면 {@code null}(BE-047)
	 * @param targetN 목표 조합 수({@code n-max}). 이 이하로 내려가면 멈춘다
	 * @param floorN 다양성 하한({@code n-floor}). 이 밑으로는 줄이지 않는다
	 */
	public record Input(
			Map<String, List<YearMonth>> rankedMonthsByCard,
			Map<String, Map<YearMonth, CardMonthScore>> scoresByCard,
			Map<String, Set<YearMonth>> unresolvedMonthsByCard,
			Map<String, Map<YearMonth, List<CashflowEntry>>> entriesByCardMonth,
			MonthlyProjectionInput baselineInput,
			OperatingPolicy policy,
			List<Money> baselineRevenue,
			List<Money> baselineNetCashflow,
			Money storeReserveWish,
			long targetN,
			long floorN) {
	}

	/**
	 * @param monthsByCard 줄인 탐색공간. 원본의 부분집합이고 카드별 순서(좋은 달 먼저)를 지킨다
	 * @param removedSlots 뺀 (카드, 월) 슬롯 수 — 등급 제거분과 그리디 제거분의 합.
	 *     {@code optimization_run.reduction_rounds} 에 그대로 들어가는 <b>감사값</b>이다.
	 *     화면 진행률로 쓰지 않는다(2026-09-21 결정 — 축소가 1초 미만이라 진행률 바가 뜰 시간이 없다)
	 * @param reachedTarget 목표 이하로 내렸는지. {@code false} 면 더 뺄 슬롯이 없어 멈춘 것이고,
	 *     호출자는 <b>거절하지 않고</b> 그대로 전수 탐색한다(FR-OPT-003, FR-AI-013)
	 */
	public record Result(Map<String, List<YearMonth>> monthsByCard, int removedSlots, boolean reachedTarget) {
	}

	public static Result trim(Input in) {
		Objects.requireNonNull(in, "in");

		Map<String, List<YearMonth>> alive = new LinkedHashMap<>();
		int removed = 0;
		for (Map.Entry<String, List<YearMonth>> e : in.rankedMonthsByCard().entrySet()) {
			List<YearMonth> kept = gradeA(e.getKey(), e.getValue(), in);
			removed += e.getValue().size() - kept.size();
			alive.put(e.getKey(), kept);
		}

		// 조합 수를 세지 않는다 — 최대 부하(카드 20장 × 12개월 = 12²⁰ ≈ 38해)에서는 long 을
		// 넘어 셀 수가 없다. 필요한 것은 "아직 목표보다 많나" 하나뿐이고, AutoPlacementSearch
		// .exceeds 가 곱하다 상한을 넘는 순간 멈춰 그 질문에만 답한다.
		long stopAt = Math.max(in.targetN(), in.floorN());
		if (!AutoPlacementSearch.exceeds(alive, stopAt)) {
			return new Result(freeze(alive), removed, !AutoPlacementSearch.exceeds(alive, in.targetN()));
		}

		Map<YearMonth, Map<String, Map<String, Long>>> conflicts = conflictTable(alive, in);

		while (AutoPlacementSearch.exceeds(alive, stopAt)) {
			Slot victim = pickVictim(alive, conflicts, in);
			if (victim == null) {
				break; // 모든 카드가 후보 1개다 — 더 뺄 수 없다. 거절하지 않고 이대로 넘긴다
			}
			alive.get(victim.cardId()).remove(victim.month());
			removed++;
		}

		return new Result(freeze(alive), removed, !AutoPlacementSearch.exceeds(alive, in.targetN()));
	}

	// ── ① 등급 ─────────────────────────────────────────────────────────────

	/**
	 * A등급만 남긴다. <b>A등급이 하나도 없으면 원본을 그대로 돌려준다</b> — 카드를 놓을 데가
	 * 없어지면 안 된다. 그때는 이미 순위가 "덜 나쁜 것 먼저"라 뒤쪽부터 그리디가 가져간다.
	 *
	 * <p>판정에 {@code evaluable} 을 쓰지 않는다. {@code baselineRevenue} 가 없으면(OQ-031)
	 * 모든 월이 {@code evaluable=false} 라 A등급이 전멸해 등급 자체가 무의미해진다.
	 * {@code fullyResolved}·{@code hasCashGap} 은 분모 없이도 유효하다.
	 */
	private static List<YearMonth> gradeA(String cardId, List<YearMonth> months, Input in) {
		Set<YearMonth> unresolved = in.unresolvedMonthsByCard().getOrDefault(cardId, Set.of());
		Map<YearMonth, CardMonthScore> scores = in.scoresByCard().getOrDefault(cardId, Map.of());
		List<YearMonth> gradeA = new ArrayList<>(months.size());
		for (YearMonth month : months) {
			CardMonthScore score = scores.get(month);
			if (!unresolved.contains(month) && score != null && !score.hasCashGap()) {
				gradeA.add(month);
			}
		}
		return gradeA.isEmpty() ? new ArrayList<>(months) : gradeA;
	}

	// ── ② 쌍별 충돌표 ───────────────────────────────────────────────────────

	/**
	 * {@code conflict(A@m, B@m) = 위험(A와 B를 같이 m에) − 위험(A만 m에) − 위험(B만 m에)}
	 *
	 * <p><b>같은 달끼리만 잰다.</b> 서로 다른 달의 두 카드는 현금이 겹치지 않는다. 매출 증가가
	 * 두 달 뒤에 오는 나비효과는 각자의 단독 점수에 이미 들어 있다.
	 *
	 * <p>값을 0 에서 자르지 않는다. 한쪽이 매출을 올리는 카드면 <b>같이 놓는 편이 나을 수</b>
	 * 있고, 그건 음수 충돌로 표현되는 게 맞다 — 그 슬롯은 빼면 손해라고 그리디가 읽는다.
	 *
	 * <p>키는 {@code month → cardA → cardB} 이고 두 방향 모두 채운다. 조회할 때 순서를
	 * 신경 쓰지 않기 위해서다.
	 */
	static Map<YearMonth, Map<String, Map<String, Long>>> conflictTable(
			Map<String, List<YearMonth>> alive, Input in) {

		Map<YearMonth, List<String>> cardsByMonth = new LinkedHashMap<>();
		for (Map.Entry<String, List<YearMonth>> e : alive.entrySet()) {
			for (YearMonth month : e.getValue()) {
				cardsByMonth.computeIfAbsent(month, m -> new ArrayList<>()).add(e.getKey());
			}
		}

		Map<YearMonth, Map<String, Map<String, Long>>> table = new LinkedHashMap<>();
		for (Map.Entry<YearMonth, List<String>> e : cardsByMonth.entrySet()) {
			YearMonth month = e.getKey();
			List<String> cards = e.getValue();
			if (cards.size() < 2) {
				continue; // 혼자 있는 달에는 충돌이 없다
			}
			cards.sort(Comparator.naturalOrder());
			for (int i = 0; i < cards.size(); i++) {
				for (int j = i + 1; j < cards.size(); j++) {
					String a = cards.get(i);
					String b = cards.get(j);
					long together = pairRisk(a, b, month, in);
					long conflict = together - risk(a, month, in) - risk(b, month, in);
					table.computeIfAbsent(month, m -> new LinkedHashMap<>())
							.computeIfAbsent(a, c -> new LinkedHashMap<>()).put(b, conflict);
					table.get(month).computeIfAbsent(b, c -> new LinkedHashMap<>()).put(a, conflict);
				}
			}
		}
		return table;
	}

	/** 두 카드를 같은 달에 함께 놓고 다시 잰다 — 전개 결과를 합쳐 {@link CardMonthScorer} 를 한 번 더 돌린다. */
	private static long pairRisk(String cardA, String cardB, YearMonth month, Input in) {
		List<CashflowEntry> merged = new ArrayList<>(entriesOf(cardA, month, in));
		merged.addAll(entriesOf(cardB, month, in));
		CardMonthScore score = CardMonthScorer.score(
				in.baselineInput(), merged, in.policy(), in.baselineRevenue(), in.baselineNetCashflow(),
				in.storeReserveWish());
		return riskAmount(score);
	}

	private static List<CashflowEntry> entriesOf(String cardId, YearMonth month, Input in) {
		return in.entriesByCardMonth().getOrDefault(cardId, Map.of()).getOrDefault(month, List.of());
	}

	private static long risk(String cardId, YearMonth month, Input in) {
		return riskAmount(in.scoresByCard().getOrDefault(cardId, Map.of()).get(month));
	}

	/**
	 * 이 배치의 "나쁨"을 <b>원 단위</b>로 하나로 만든다. 카드가 달라도 직접 비교돼야 하므로
	 * 정규화하지 않는다.
	 *
	 * <p>{@code shortfallTotal}(목표 미달 합계)이 정본이다. 그런데 {@code baselineRevenue} 가
	 * 없으면(OQ-031 — FIN-I01 이 월별 매출 전망을 주기 전까지 프로덕션의 기본 상태다) 목표선
	 * 자체를 못 그어 그 값이 {@code null} 이다. 그때는 항상 계산되는 {@code minimumCashBuffer}
	 * 로 "현금이 얼마나 깊게 마이너스로 갔나"를 쓴다. 한 Run 안에서는 둘 중 하나로 일관되므로
	 * 순위 비교가 성립한다 — 0원 미달로 가장하지 않는다(BR-007).
	 */
	private static long riskAmount(CardMonthScore score) {
		if (score == null) {
			return 0L;
		}
		if (score.evaluable() && score.shortfallTotal() != null) {
			return score.shortfallTotal().won();
		}
		Money buffer = score.minimumCashBuffer();
		return buffer != null && buffer.isNegative() ? -buffer.won() : 0L;
	}

	// ── ③ 그리디 ───────────────────────────────────────────────────────────

	private record Slot(String cardId, YearMonth month) {
	}

	/**
	 * {@code 제거 순위 = 그 달 혼잡에 기여하는 정도 − 그 카드가 밀려날 때 늘어나는 미달}
	 *
	 * <p><b>"덩치 크면서, 갈 데 있는 애부터"</b> 다. 혼잡만 보면 못 정한다 — 12월이 제일 박
	 * 터진다는 것까지는 알아도, 그중 누구를 뺄지는 금액만으로 못 고른다. 금액이 더 큰
	 * 설비교체가 12월에만 놓을 수 있으면 못 빼기 때문이다. 그래서 둘째 항이 필요하다.
	 *
	 * <p><b>차선이 나빠질수록 빼기 어려워진다.</b> 후보가 줄면 차선도 나빠져 손해 항이 커진다 —
	 * 한 카드만 계속 깎이는 것을 막는 자동 브레이크다.
	 *
	 * @return 뺄 슬롯. 모든 카드가 후보 1개면 {@code null}
	 */
	private static Slot pickVictim(
			Map<String, List<YearMonth>> alive,
			Map<YearMonth, Map<String, Map<String, Long>>> conflicts,
			Input in) {

		Slot best = null;
		long bestScore = 0;
		for (Map.Entry<String, List<YearMonth>> e : alive.entrySet()) {
			String cardId = e.getKey();
			List<YearMonth> months = e.getValue();
			if (months.size() <= 1) {
				continue; // 카드당 마지막 1개는 못 뺀다 — 놓을 데는 남겨둔다
			}
			// months 는 좋은 달 먼저다. 최선을 빼야만 차선으로 밀려난다.
			long bestRisk = risk(cardId, months.get(0), in);
			long runnerUpRisk = risk(cardId, months.get(1), in);
			long lossIfBestRemoved = runnerUpRisk - bestRisk;

			for (int i = 0; i < months.size(); i++) {
				YearMonth month = months.get(i);
				long score = crowding(cardId, month, alive, conflicts)
						- (i == 0 ? lossIfBestRemoved : 0L);
				if (best == null || score > bestScore
						|| (score == bestScore && isEarlier(cardId, month, best))) {
					best = new Slot(cardId, month);
					bestScore = score;
				}
			}
		}
		return best;
	}

	/** 이 슬롯이 그 달에서 아직 살아 있는 다른 카드들에게 주는 타격의 합. 빼면 그만큼 풀린다. */
	private static long crowding(
			String cardId, YearMonth month,
			Map<String, List<YearMonth>> alive,
			Map<YearMonth, Map<String, Map<String, Long>>> conflicts) {

		Map<String, Long> row = conflicts.getOrDefault(month, Map.of()).get(cardId);
		if (row == null) {
			return 0L;
		}
		long sum = 0;
		for (Map.Entry<String, Long> e : row.entrySet()) {
			List<YearMonth> otherMonths = alive.get(e.getKey());
			if (otherMonths != null && otherMonths.contains(month)) {
				sum += e.getValue();
			}
		}
		return sum;
	}

	/** 동점을 (카드 ID, 월) 오름차순으로 깬다 — 뽑히는 슬롯까지 결정론으로 만든다(NFR-002). */
	private static boolean isEarlier(String cardId, YearMonth month, Slot incumbent) {
		int byCard = cardId.compareTo(incumbent.cardId());
		return byCard != 0 ? byCard < 0 : month.isBefore(incumbent.month());
	}

	// ── 공통 ───────────────────────────────────────────────────────────────

	/**
	 * <b>{@code Map.copyOf} 를 쓰지 않는다.</b> 그쪽은 삽입 순서를 버려서 카드 순서가 해시에
	 * 따라 달라지고, {@link RankSumEnumerator} 의 열거 순서가 실행마다 바뀐다(NFR-002 위반).
	 */
	private static Map<String, List<YearMonth>> freeze(Map<String, List<YearMonth>> alive) {
		Map<String, List<YearMonth>> frozen = new LinkedHashMap<>();
		alive.forEach((cardId, months) -> frozen.put(cardId, List.copyOf(months)));
		return java.util.Collections.unmodifiableMap(frozen);
	}
}
