package com.ssafy.apseogage.simulation.engine.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 현금흐름 시뮬레이션 엔진 — <b>순수 계산</b> (FR-SIM-002~010, NFR-001).
 *
 * <p><b>레퍼런스 A.</b> 이 프로젝트에서 규칙이 가장 엄격한 클래스다. 새 도메인 로직을 쓸 때 여기를 본다.
 *
 * <p>이 클래스가 하지 않는 것 — ArchUnit 이 테스트로 막는다:
 * <ul>
 *   <li>Spring 애노테이션을 붙이지 않는다. {@code new SimulationEngine()} 으로 만든다
 *   <li>Repository · Internal REST 를 부르지 않는다. {@link TwinSnapshot} 을 <b>인자로 받는다</b>
 *   <li>{@code LocalDate.now()} 를 부르지 않는다. 기준일은 {@link PlanningPeriod} 로 <b>주입받는다</b>
 *   <li>{@code double} 을 쓰지 않는다. 금액은 {@link Money} 원 단위 정수다
 * </ul>
 *
 * <p>그래서 이 클래스는 컨테이너 없이 테스트된다. 백테스트(FR-BT-003)는 {@code baseDate} 만
 * 과거로 바꿔 같은 코드를 그대로 돌린다.
 *
 * <p><b>결정론</b>(NFR-001): 같은 {@code engineVersion} + 같은 입력이면 원 단위까지 같은 결과다.
 * {@code HashMap} 순회처럼 순서가 보장되지 않는 자료구조를 계산 경로에 두지 않는다.
 */
public final class SimulationEngine {

	/**
	 * 계산 규칙이 바뀌면 올린다. 결과에 기록되어 재현에 쓰인다 (FR-SIM-015).
	 * 이 값을 올리지 않고 계산을 바꾸면 과거 결과를 재현할 수 없게 된다.
	 */
	public static final String ENGINE_VERSION = "1.0.0";

	/**
	 * 기간 전체의 현금흐름을 계산한다.
	 *
	 * @param snapshot Twin 스냅샷. 한 Run 안에서 모든 후보가 같은 것을 쓴다
	 * @param period 기준일과 계산 기간. 기준일은 바깥에서 정한다
	 * @param scenarioEntries Decision Card 가 만들어낸 추가 현금흐름. 없으면 빈 리스트
	 */
	public SimulationOutcome run(
			TwinSnapshot snapshot, PlanningPeriod period, List<CashflowEntry> scenarioEntries) {

		Objects.requireNonNull(snapshot, "snapshot");
		Objects.requireNonNull(period, "period");
		Objects.requireNonNull(scenarioEntries, "scenarioEntries");

		CashflowTimeline timeline = buildTimeline(snapshot, period, scenarioEntries);

		CashflowTimeline.Point lowest = timeline.lowestPoint();
		SafetyMargin margin =
				SafetyMargin.of(lowest.closingBalance(), lowest.date(), snapshot.minimumReserve());

		return new SimulationOutcome(
				ENGINE_VERSION,
				snapshot.storeId(),
				snapshot.twinVersion(),
				timeline,
				findCashGap(timeline, lowest),
				findReserveBreach(timeline, snapshot.minimumReserve()),
				margin);
	}

	private CashflowTimeline buildTimeline(
			TwinSnapshot snapshot, PlanningPeriod period, List<CashflowEntry> scenarioEntries) {

		// Twin 의 흐름과 시나리오의 흐름을 합쳐 날짜순으로 고정한다.
		// 정렬을 날짜만으로 하면 같은 날 항목의 순서가 입력 순서에 좌우된다.
		// 합계는 순서와 무관하지만, 순서가 흔들리면 나중에 구간을 쪼갤 때 결과가 갈릴 수 있어
		// origin 까지 넣어 완전한 순서를 만든다 (NFR-001).
		List<CashflowEntry> all = new ArrayList<>(snapshot.entries().size() + scenarioEntries.size());
		all.addAll(snapshot.entries());
		all.addAll(scenarioEntries);
		all.sort(Comparator.comparing(CashflowEntry::date)
				.thenComparing(e -> e.origin().name())
				.thenComparing(e -> e.amount().won()));

		List<CashflowTimeline.Point> points = new ArrayList<>();
		Money balance = snapshot.openingBalance();
		int cursor = 0;

		for (PlanningPeriod.Bucket bucket : period.buckets()) {
			Money opening = balance;
			Money inflow = Money.ZERO;
			Money outflow = Money.ZERO;

			// 정렬돼 있으므로 앞에서부터 한 번만 훑는다.
			// 기간 시작 이전 항목은 건너뛴다 — 이미 openingBalance 에 반영된 것으로 본다.
			while (cursor < all.size() && all.get(cursor).date().isBefore(bucket.start())) {
				cursor++;
			}
			while (cursor < all.size() && bucket.contains(all.get(cursor).date())) {
				Money amount = all.get(cursor).amount();
				if (amount.isNegative()) {
					outflow = outflow.plus(amount.abs());
				} else {
					inflow = inflow.plus(amount);
				}
				cursor++;
			}

			balance = opening.plus(inflow).minus(outflow);
			points.add(new CashflowTimeline.Point(
					bucket.start(), bucket.granularity(), opening, inflow, outflow, balance));
		}
		return new CashflowTimeline(points);
	}

	/**
	 * Cash Gap 판정 (BR-005, FR-SIM-005, FR-SIM-008, FR-SIM-010).
	 *
	 * <p>종료 잔액이 0원 미만인 <b>첫</b> 구간이 시작점이고, 그 뒤 0원 이상으로 돌아온 첫 구간이 회복 시점이다.
	 * 회복이 없으면 {@code recoveredOn} 은 {@code null} 이다 — '기간 내 회복 없음'.
	 */
	private CashGap findCashGap(CashflowTimeline timeline, CashflowTimeline.Point lowest) {
		List<CashflowTimeline.Point> points = timeline.points();

		int first = -1;
		for (int i = 0; i < points.size(); i++) {
			if (points.get(i).isCashGap()) {
				first = i;
				break;
			}
		}
		if (first < 0) {
			return null;
		}

		LocalDate recoveredOn = null;
		for (int i = first + 1; i < points.size(); i++) {
			if (!points.get(i).isCashGap()) {
				recoveredOn = points.get(i).date();
				break;
			}
		}

		// 최대 부족액 = 최저 잔액의 절댓값 (FR-SIM-008).
		// Cash Gap 이 있다는 것은 최저 잔액이 음수라는 뜻이다.
		return new CashGap(points.get(first).date(), lowest.closingBalance().abs(), recoveredOn);
	}

	/**
	 * 최소 유지 잔액 위반 판정 (BR-006, FR-SIM-006, FR-SIM-010).
	 *
	 * <p>Cash Gap 과 <b>독립적으로</b> 판정한다. 잔액이 음수인 구간은 여기 해당하지 않는다 —
	 * 그건 Cash Gap 이고, 둘을 섞으면 화면이 양수 잔액을 Cash Gap 으로 표시하게 된다 (FR-RES-014).
	 */
	private ReserveBreach findReserveBreach(CashflowTimeline timeline, Money minimumReserve) {
		List<CashflowTimeline.Point> points = timeline.points();

		int first = -1;
		for (int i = 0; i < points.size(); i++) {
			if (points.get(i).isReserveBreach(minimumReserve)) {
				first = i;
				break;
			}
		}
		if (first < 0) {
			return null;
		}

		LocalDate recoveredOn = null;
		for (int i = first + 1; i < points.size(); i++) {
			if (points.get(i).closingBalance().isAtLeast(minimumReserve)) {
				recoveredOn = points.get(i).date();
				break;
			}
		}
		return new ReserveBreach(points.get(first).date(), minimumReserve, recoveredOn);
	}

	/**
	 * 30일 일별 원장 계산 (BE-021, Spec 2026-09-10-daily-cashflow-engine).
	 *
	 * <p>기존 {@link #run}(월/일 결합 경로)과는 별도 진입점이다. 지표를 {@code run()}에서 뽑으면
	 * 월별 구간 값이 섞인다 — Spec §핵심설계 참조. 두 경로는 결합하지 않는다(BE-023이 나중에 정리한다).
	 *
	 * <p>{@code balanceAsOf} 이전 흐름은 이미 {@code openingBalance}에 반영됐다고 보고 버리지만,
	 * {@code balanceAsOf}와 {@code baseDate} 사이(둘 다 포함하지 않는 구간 제외, 즉
	 * {@code balanceAsOf <= date < baseDate})에 있는 흐름은 <b>첫 칸(baseDate)에 접는다</b> —
	 * 버리면 첫 칸 시작 잔액이 실제와 어긋난다.
	 *
	 * @throws IllegalArgumentException 금액 overflow (FR-NORM-003) — 호출자가 {@code INVALID_JOB_INPUT}
	 *     으로 바꾼다. 원인({@code ArithmeticException})은 {@link Throwable#getCause()}로 확인한다
	 */
	public DailyLedger runDaily(DailyLedgerInput input) {
		Objects.requireNonNull(input, "input");

		List<CashflowEntry> all = new ArrayList<>(input.entries());
		all.sort(DailyLedger.EVENT_ORDER);

		PlanningPeriod period = new PlanningPeriod(input.baseDate(), PlanningPeriod.DEFAULT_DAILY_DAYS, 0);
		List<PlanningPeriod.Bucket> buckets = period.buckets();

		List<DailyLedger.Day> days = new ArrayList<>(buckets.size());
		Money balance = input.openingBalance();
		int cursor = 0;

		try {
			for (int b = 0; b < buckets.size(); b++) {
				PlanningPeriod.Bucket bucket = buckets.get(b);
				Money opening = balance;
				Money inflow = Money.ZERO;
				Money outflow = Money.ZERO;
				List<CashflowEntry> dayEvents = new ArrayList<>();

				// balanceAsOf 이전 항목은 이미 openingBalance 에 반영된 것으로 보고 건너뛴다.
				while (cursor < all.size() && all.get(cursor).date().isBefore(input.balanceAsOf())) {
					cursor++;
				}
				// balanceAsOf ~ baseDate 사이(첫 칸 이전 구간)의 흐름은 첫 칸에 접는다.
				boolean isFirstBucket = (b == 0);
				while (cursor < all.size()
						&& (bucket.contains(all.get(cursor).date())
								|| (isFirstBucket && all.get(cursor).date().isBefore(bucket.start())))) {
					CashflowEntry entry = all.get(cursor);
					Money amount = entry.amount();
					if (amount.isNegative()) {
						outflow = outflow.plus(amount.abs());
					} else {
						inflow = inflow.plus(amount);
					}
					dayEvents.add(entry);
					cursor++;
				}

				balance = opening.plus(inflow).minus(outflow);
				days.add(new DailyLedger.Day(
						bucket.start(), opening, inflow, outflow, balance, input.confidenceLevel(), dayEvents));
			}
		} catch (ArithmeticException overflow) {
			// Money.plus/minus 는 Math.addExact/subtractExact 로 overflow 시 ArithmeticException 을
			// 던진다. 이건 시스템 오류가 아니라 입력값이 비정상적으로 크다는 뜻이라 입력 오류로 분류한다
			// (FR-NORM-003, Spec §예외 상황).
			throw new IllegalArgumentException("금액 계산이 overflow 됐다: " + overflow.getMessage(), overflow);
		}

		DailyRisk risk = computeDailyRisk(days, input.minimumReserve());
		return new DailyLedger(input.storeId(), input.twinVersion(), input.baseDate(), days, risk);
	}

	private DailyRisk computeDailyRisk(List<DailyLedger.Day> days, Money minimumReserve) {
		int lowestIndex = 0;
		for (int i = 1; i < days.size(); i++) {
			if (days.get(i).endingBalance().isLessThan(days.get(lowestIndex).endingBalance())) {
				lowestIndex = i;
			}
		}
		Money minimumBalance = days.get(lowestIndex).endingBalance();
		LocalDate minimumBalanceAt = days.get(lowestIndex).date();
		Money maximumShortfall = minimumBalance.isNegative() ? minimumBalance.abs() : Money.ZERO;
		Money minimumReserveMargin = minimumBalance.minus(minimumReserve);

		LocalDate firstCashGapAt = null;
		LocalDate cashGapRecoveryAt = null;
		LocalDate firstReserveBreachAt = null;
		LocalDate reserveRecoveryAt = null;

		for (int i = 0; i < days.size(); i++) {
			DailyLedger.Day day = days.get(i);
			if (firstCashGapAt == null && day.isCashGap()) {
				firstCashGapAt = day.date();
			} else if (firstCashGapAt != null && cashGapRecoveryAt == null && !day.isCashGap()) {
				cashGapRecoveryAt = day.date();
			}
			if (firstReserveBreachAt == null && day.isReserveBreach(minimumReserve)) {
				firstReserveBreachAt = day.date();
			} else if (firstReserveBreachAt != null && reserveRecoveryAt == null
					&& !day.isReserveBreach(minimumReserve)) {
				reserveRecoveryAt = day.date();
			}
		}

		return new DailyRisk(
				minimumReserve,
				firstCashGapAt,
				firstReserveBreachAt,
				minimumBalance,
				minimumBalanceAt,
				maximumShortfall,
				minimumReserveMargin,
				cashGapRecoveryAt,
				reserveRecoveryAt);
	}
}
