package com.ssafy.apseogage.financial.pattern.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * 한 상대방의 거래를 <b>서로 다른 반복 흐름</b>으로 나눈다 (FR-NORM-004, FR-NORM-005).
 *
 * <h2>왜 필요한가</h2>
 * 같은 상대방에게 성격이 다른 지출이 함께 나갈 수 있다 — 건물관리 업체에 <b>매월 월세</b>와
 * <b>매주 청소료</b>를 보내는 경우다. 상대방으로만 묶어 한 번에 주기를 판정하면 둘 중
 * 하나만 남고, 평균 금액은 두 흐름이 섞인 값이 된다. 매주 10 만원 13 건과 매월 100 만원
 * 3 건을 합치면 <b>430 만원 / 16 건 = 268,750 원</b> 이라는, 어느 쪽도 아닌 숫자가 나온다.
 *
 * <p>{@link CandidateKey} 가 주기를 키에 포함하는 이유가 이것이다. 둘은 서로 다른 반복이다.
 *
 * <h2>추출 순서 — 주간을 먼저 뺀다</h2>
 * <ol>
 *   <li><b>{@code WEEKLY}</b> — 같은 요일에 3 회 이상. 요일별로 묶는다
 *   <li><b>{@code MONTHLY}</b> — 같은 일자에 3 회 이상인 날을 앵커로 잡고 각 달에서 하나씩
 *   <li><b>{@code BUSINESS_DAY}</b> — 남은 전부
 * </ol>
 *
 * <p>월간을 먼저 빼면 <b>주간 거래가 가짜 월간을 만든다.</b> 매주 월요일 거래의 일자는
 * {@code 5, 12, 19, 26, 2, 9, 16, 23, ...} 처럼 흩어지는데, 그중 2 일·9 일·16 일·23 일은
 * 달을 넘겨 두 번씩 나타난다. 28 일 간격의 세 건을 모으면 월 주기 판정을 통과한다.
 * 요일이 같은 흐름을 먼저 떼어내면 그 일이 생기지 않는다.
 *
 * <p>반대로 <b>월간 거래가 가짜 주간을 만들지는 못한다</b> — 매월 같은 일자는 요일이
 * 흩어지고, 우연히 같은 요일에 3 회 모여도 간격이 28 일 이상이라 주 주기 임계값에 걸린다.
 *
 * <h2>흐름을 뺄 때는 검증한 뒤에만 뺀다</h2>
 * 후보 흐름을 {@link Periodicity#analyze} 로 먼저 확인하고, 통과한 것만 제거한다.
 * 검증 없이 제거하면 우연히 모인 세 건이 진짜 흐름의 근거 거래를 빼앗아 간다.
 *
 * <h2>앵커 방식은 사슬을 만들지 않는다</h2>
 * 월간 추출은 최빈 일자를 <b>앵커</b>로 잡고 {@code |일자 - 앵커| <= 3} 인 것만 흡수한다.
 * 모두 고정된 하나의 기준과 비교하므로 {@code 25 → 26 → 27} 처럼 이어지지 않는다.
 * {@link PayeeClusterer} 가 날짜 오차를 거부한 이유는 그 사슬이었고, 여기엔 해당하지 않는다.
 *
 * <p><b>한계.</b> 앵커에서 4 일 이상 벗어난 건은 흐름에 들어가지 않아 근거 거래에서 빠진다.
 * 말일 근처(31 일 ↔ 1 일)의 되돌림도 보지 않는다. 지급일이 크게 흔들리는 반복은 사용자
 * 확인에 맡긴다.
 */
final class RecurringStreamSplitter {

	/** 월간 앵커로 인정할 최소 <b>정확 일자</b> 반복 횟수. */
	private static final int MONTHLY_ANCHOR_MIN_HITS = 3;

	/** 앵커에서 이만큼까지 벗어난 건을 같은 흐름으로 흡수한다. */
	private static final int MONTHLY_ANCHOR_TOLERANCE_DAYS = 3;

	/** 요일 묶음으로 인정할 최소 횟수. */
	private static final int WEEKLY_MIN_HITS = 3;

	private RecurringStreamSplitter() {
	}

	/**
	 * 거래를 반복 흐름별로 나눈다.
	 *
	 * @param samples 한 {@link MerchantGroup} 의 거래. 순서는 상관없다
	 * @return 흐름 목록. 각 흐름은 발생일 오름차순이며 서로 겹치지 않는다.
	 *         어느 흐름에도 들지 못한 거래는 버려진다 — 반복이 아니라는 뜻이다
	 */
	static List<List<CashFlowSample>> split(List<CashFlowSample> samples) {
		List<CashFlowSample> remaining = new ArrayList<>(samples);
		remaining.sort(ORDER);

		List<List<CashFlowSample>> streams = new ArrayList<>();
		extractWeekly(remaining, streams);
		extractMonthly(remaining, streams);

		// 남은 전부를 영업일 후보로 한 번 시도한다. Periodicity 가 임계값으로 걸러낸다.
		if (!remaining.isEmpty() && accepts(remaining, Frequency.BUSINESS_DAY)) {
			streams.add(List.copyOf(remaining));
		}
		return List.copyOf(streams);
	}

	/** 발생일 → 식별자 순. 같은 날 거래의 순서를 고정한다 (FR-NORM-004). */
	private static final Comparator<CashFlowSample> ORDER = Comparator
			.comparing(CashFlowSample::occurredOn)
			.thenComparingLong(CashFlowSample::cashFlowEventId);

	private static void extractWeekly(
			List<CashFlowSample> remaining, List<List<CashFlowSample>> streams) {

		// 요일 순서로 순회한다 — 결과가 순회 순서에 달리지 않게 고정한다.
		for (DayOfWeek day : DayOfWeek.values()) {
			List<CashFlowSample> group = remaining.stream()
					.filter(sample -> sample.occurredOn().getDayOfWeek() == day)
					.toList();
			if (group.size() < WEEKLY_MIN_HITS || !accepts(group, Frequency.WEEKLY)) {
				continue;
			}
			streams.add(group);
			remaining.removeAll(group);
		}
	}

	private static void extractMonthly(
			List<CashFlowSample> remaining, List<List<CashFlowSample>> streams) {

		// 흐름을 하나 뺄 때마다 다시 시도한다 — 한 상대방에 월세와 보험료가 함께 있을 수 있다.
		while (true) {
			Optional<Integer> anchor = anchorDayOfMonth(remaining);
			if (anchor.isEmpty()) {
				return;
			}
			List<CashFlowSample> stream = pickOnePerMonth(remaining, anchor.get());
			if (stream.size() < MONTHLY_ANCHOR_MIN_HITS || !accepts(stream, Frequency.MONTHLY)) {
				return;
			}
			streams.add(stream);
			remaining.removeAll(stream);
		}
	}

	/**
	 * 최빈 일자. 동점이면 작은 일자를 쓴다.
	 *
	 * <p>{@link #MONTHLY_ANCHOR_MIN_HITS} 회 이상 <b>정확히 같은 일자</b>에 나온 날만
	 * 앵커가 된다. 이 조건이 없으면 두 번씩 나타나는 일자를 앵커로 잡아 흩어진 거래를
	 * 월 흐름으로 모아버린다.
	 */
	private static Optional<Integer> anchorDayOfMonth(List<CashFlowSample> samples) {
		Map<Integer, Integer> hits = new TreeMap<>();
		for (CashFlowSample sample : samples) {
			hits.merge(sample.occurredOn().getDayOfMonth(), 1, Integer::sum);
		}
		Integer anchor = null;
		int best = 0;
		for (Map.Entry<Integer, Integer> entry : hits.entrySet()) {
			// 오름차순 순회 + 초과 비교 = 동점이면 작은 일자가 남는다.
			if (entry.getValue() > best) {
				anchor = entry.getKey();
				best = entry.getValue();
			}
		}
		return best >= MONTHLY_ANCHOR_MIN_HITS ? Optional.ofNullable(anchor) : Optional.empty();
	}

	/**
	 * 달마다 앵커에 가장 가까운 한 건씩 고른다.
	 *
	 * <p>한 달에 두 건이 있으면 그중 하나만 월 흐름에 들어간다 — 월 반복은 달마다 한 번이다.
	 * 같은 거리면 이른 날짜, 그다음 식별자 순으로 고정한다.
	 */
	private static List<CashFlowSample> pickOnePerMonth(List<CashFlowSample> samples, int anchor) {
		Map<YearMonth, CashFlowSample> picks = new TreeMap<>();
		for (CashFlowSample sample : samples) {
			LocalDate date = sample.occurredOn();
			if (Math.abs(date.getDayOfMonth() - anchor) > MONTHLY_ANCHOR_TOLERANCE_DAYS) {
				continue;
			}
			picks.merge(YearMonth.from(date), sample, (kept, other) -> closerTo(anchor, kept, other));
		}
		return List.copyOf(picks.values());
	}

	private static CashFlowSample closerTo(int anchor, CashFlowSample kept, CashFlowSample other) {
		int keptDistance = Math.abs(kept.occurredOn().getDayOfMonth() - anchor);
		int otherDistance = Math.abs(other.occurredOn().getDayOfMonth() - anchor);
		if (keptDistance != otherDistance) {
			return keptDistance < otherDistance ? kept : other;
		}
		return ORDER.compare(kept, other) <= 0 ? kept : other;
	}

	/** 이 거래 집합이 그 주기로 판정되는가. 통과한 흐름만 제거한다. */
	private static boolean accepts(List<CashFlowSample> stream, Frequency expected) {
		List<LocalDate> occurrences = stream.stream()
				.map(CashFlowSample::occurredOn)
				.sorted()
				.toList();
		return Periodicity.analyze(occurrences)
				.filter(periodicity -> periodicity.frequency() == expected)
				.isPresent();
	}
}
