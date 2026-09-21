package com.ssafy.apseogage.simulation.optimization.domain;

import com.ssafy.apseogage.simulation.engine.domain.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 사전식 순위 + 1단계 허용오차 밴딩(BE-033 Spec 2026-09-14-be033-auto-placement-candidate-search §5).
 *
 * <p>가중합이 아니다. 1단계 기준에서 승부가 나면 2·3단계를 보지 않는다(BR-040, FR-OPT-007).
 *
 * <pre>
 * KEEP_RESERVE  : 목표 미달 합계(작을수록 좋음) -&gt; 최저 현금 여유(클수록 좋음) -&gt; 미달 월 수(작을수록 좋음)
 * MAX_REVENUE   : 12개월 계획 매출 합계(클수록 좋음) -&gt; 운영손익(클수록 좋음) -&gt; 현금 여유(클수록 좋음)
 * </pre>
 *
 * <p><b>2026-09-21 — KEEP_RESERVE 의 2·3단계 순서를 바꿨다</b>(FR-SCN-031, BE-047). 유보 목표가
 * 월 순현금흐름 기준(V7)이 되면서 통장 잔액이 1단계 기준에서 빠졌다 — 그대로 두면 통장 100만인
 * 가게와 2억인 가게가 같은 점수를 받는다. 미달 합계가 같을 때 <b>현금이 더 두둑하게 남는 배치</b>가
 * 앞서도록 최저 현금 여유를 2단계로 올렸다.
 *
 * <p><b>1단계 기준에만</b> 허용오차 밴딩을 적용한다. 전체 최고값(best)을 고정 기준으로 밴드를
 * 만들고, 밴드 안의 후보만 2단계 기준으로 재정렬한다. <b>후보끼리 짝지어 "오차 이내면 같다"고
 * 비교하지 않는다.</b> 짝비교로 만들면 추이성이 깨진다 — A~B, B~C 인데 A~C 가 아닐 수 있어
 * {@link Comparator} 계약을 위반하고, 1등이 입력 순서에 따라 달라진다(재현성 상실). 그래서 이
 * 클래스는 밴드 소속 여부를 <b>고정된 전체 최고값 하나</b>로만 판정한 뒤 in-band/out-of-band
 * 두 그룹으로 나눠 각각 독립적으로 정렬하고 이어붙인다.
 */
public final class LexicographicRanking {

	private LexicographicRanking() {
	}

	/** 이 후보가 배치한 (카드, 월) 하나. 동점 후보 사이의 최종 결정론적 순서를 만드는 데 쓴다. */
	public record PlacementAssignment(String cardId, YearMonth month) implements Comparable<PlacementAssignment> {

		public PlacementAssignment {
			Objects.requireNonNull(cardId, "cardId");
			Objects.requireNonNull(month, "month");
		}

		@Override
		public int compareTo(PlacementAssignment other) {
			int cmp = month.compareTo(other.month);
			return cmp != 0 ? cmp : cardId.compareTo(other.cardId);
		}
	}

	/**
	 * @param shortfallTotal 월별 목표 미달 합계(BR-046 {@code TARGET_SHORTFALL}의 합)
	 * @param shortfallMonthCount 미달이 발생한 월 수
	 * @param minimumCashBuffer 12개월 중 최저 현금 여유(음수 가능)
	 */
	public record KeepReserveCandidate(
			String candidateId,
			Money shortfallTotal,
			int shortfallMonthCount,
			Money minimumCashBuffer,
			List<PlacementAssignment> assignments) {

		public KeepReserveCandidate {
			assignments = List.copyOf(assignments);
		}
	}

	/**
	 * @param plannedRevenueTotal 12개월 계획 매출 합계(BR-040 — 잔액 합계로 대체하지 않는다)
	 * @param operatingResult 모델 포함 운영손익
	 * @param minimumCashBuffer 12개월 중 최저 현금 여유(음수 가능)
	 */
	public record MaxRevenueCandidate(
			String candidateId,
			Money plannedRevenueTotal,
			Money operatingResult,
			Money minimumCashBuffer,
			List<PlacementAssignment> assignments) {

		public MaxRevenueCandidate {
			assignments = List.copyOf(assignments);
		}
	}

	/** {@code KEEP_RESERVE} 순위. 밴드 안: 최저 여유 desc -&gt; 미달 월 수 asc. 밴드 밖: 미달 합계 asc. */
	public static List<KeepReserveCandidate> rankKeepReserve(
			List<KeepReserveCandidate> candidates, BigDecimal tolerance) {
		Objects.requireNonNull(candidates, "candidates");
		requireNonNegativeTolerance(tolerance);
		if (candidates.isEmpty()) {
			return List.of();
		}

		Money best = candidates.stream()
				.map(KeepReserveCandidate::shortfallTotal)
				.min(Money::compareTo)
				.orElseThrow();
		// best 가 음수여도(예: 여유 지표를 쓰는 다른 호출부) best*(1+e) 는 절댓값 방향이 아니라
		// 부호 방향으로 밴드를 넓혀 오히려 좁아질 수 있다 — best 자체가 밴드 밖으로 밀려날 수도
		// 있다. |best|*e 를 더하는 오프셋 방식은 best 의 부호와 무관하게 "best 보다 |best|*e
		// 안쪽으로 더 나쁜 값까지" 를 뜻해 항상 옳다.
		Money bandLimit = best.plus(scale(best.abs(), tolerance));

		List<KeepReserveCandidate> inBand = new ArrayList<>();
		List<KeepReserveCandidate> outOfBand = new ArrayList<>();
		for (KeepReserveCandidate candidate : candidates) {
			(candidate.shortfallTotal().compareTo(bandLimit) <= 0 ? inBand : outOfBand).add(candidate);
		}

		inBand.sort(Comparator.comparing(KeepReserveCandidate::minimumCashBuffer).reversed()
				.thenComparingInt(KeepReserveCandidate::shortfallMonthCount)
				.thenComparing((a, b) -> compareAssignments(a.assignments(), b.assignments())));
		outOfBand.sort(Comparator.comparing(KeepReserveCandidate::shortfallTotal)
				.thenComparing((a, b) -> compareAssignments(a.assignments(), b.assignments())));

		List<KeepReserveCandidate> result = new ArrayList<>(inBand.size() + outOfBand.size());
		result.addAll(inBand);
		result.addAll(outOfBand);
		return List.copyOf(result);
	}

	/** {@code MAX_REVENUE} 순위. 밴드 안: 운영손익 desc -&gt; 최저 여유 desc. 밴드 밖: 계획 매출 desc. */
	public static List<MaxRevenueCandidate> rankMaxRevenue(
			List<MaxRevenueCandidate> candidates, BigDecimal tolerance) {
		Objects.requireNonNull(candidates, "candidates");
		requireNonNegativeTolerance(tolerance);
		if (candidates.isEmpty()) {
			return List.of();
		}

		Money best = candidates.stream()
				.map(MaxRevenueCandidate::plannedRevenueTotal)
				.max(Money::compareTo)
				.orElseThrow();
		// KEEP_RESERVE 와 같은 이유로 |best|*e 를 빼는 오프셋 방식을 쓴다 — best 부호와 무관하다.
		Money bandLimit = best.minus(scale(best.abs(), tolerance));

		List<MaxRevenueCandidate> inBand = new ArrayList<>();
		List<MaxRevenueCandidate> outOfBand = new ArrayList<>();
		for (MaxRevenueCandidate candidate : candidates) {
			(candidate.plannedRevenueTotal().compareTo(bandLimit) >= 0 ? inBand : outOfBand).add(candidate);
		}

		inBand.sort(Comparator.comparing(MaxRevenueCandidate::operatingResult)
				.reversed()
				.thenComparing(Comparator.comparing(MaxRevenueCandidate::minimumCashBuffer).reversed())
				.thenComparing((a, b) -> compareAssignments(a.assignments(), b.assignments())));
		outOfBand.sort(Comparator.comparing(MaxRevenueCandidate::plannedRevenueTotal)
				.reversed()
				.thenComparing((a, b) -> compareAssignments(a.assignments(), b.assignments())));

		List<MaxRevenueCandidate> result = new ArrayList<>(inBand.size() + outOfBand.size());
		result.addAll(inBand);
		result.addAll(outOfBand);
		return List.copyOf(result);
	}

	/** 실행 월 오름차순 -&gt; 카드 ID 오름차순으로 정렬한 배정 목록을 원소별로 비교한다. */
	private static int compareAssignments(List<PlacementAssignment> a, List<PlacementAssignment> b) {
		List<PlacementAssignment> sortedA = a.stream().sorted().toList();
		List<PlacementAssignment> sortedB = b.stream().sorted().toList();
		int n = Math.min(sortedA.size(), sortedB.size());
		for (int i = 0; i < n; i++) {
			int cmp = sortedA.get(i).compareTo(sortedB.get(i));
			if (cmp != 0) {
				return cmp;
			}
		}
		return Integer.compare(sortedA.size(), sortedB.size());
	}

	private static Money scale(Money base, BigDecimal factor) {
		long won = BigDecimal.valueOf(base.won())
				.multiply(factor)
				.setScale(0, RoundingMode.HALF_UP)
				.longValueExact();
		return Money.of(won);
	}

	private static void requireNonNegativeTolerance(BigDecimal tolerance) {
		Objects.requireNonNull(tolerance, "tolerance");
		if (tolerance.signum() < 0) {
			throw new IllegalArgumentException("허용오차는 음수일 수 없다: " + tolerance);
		}
	}
}
