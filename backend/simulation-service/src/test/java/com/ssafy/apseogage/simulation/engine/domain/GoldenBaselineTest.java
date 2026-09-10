package com.ssafy.apseogage.simulation.engine.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/**
 * 골든 데이터셋 대조 — Engine 결과가 <b>정답과 원 단위로 같은가</b>
 * (FR-BT-001, FR-BT-002, FR-BT-003, FR-SIM-003, NFR-001, NFR-002).
 *
 * <h2>두 축을 따로 계산한다</h2>
 * FR-TWIN-007 인수조건은 "2026-09 기준이면 <b>2026-09~2027-08</b> 의 12칸이다.
 * 30일 뒤에 12개월을 붙이지 않는다" 이고, FR-SIM-003 도 "12개월 축에 30일을 추가하지 않는다" 다.
 * 그래서 {@code PlanningPeriod(baseDate, 30, 0)} 과 {@code PlanningPeriod(baseDate, 0, 12)} 를
 * <b>같은 입력으로 각각</b> 돌린다. {@code PlanningPeriod(baseDate, 30, 12)} 로 부르면
 * 2026-10~2027-09 가 되어 사실상 13개월이 된다 (OQ-021).
 *
 * <h2>앵커</h2>
 * 기대값을 전부 JSON 에서 읽으면 생성기 규칙을 잘못 바꿔 재생성했을 때 데이터와 기대값이
 * 함께 움직여 통과한다. 그래서 손으로 계산한 값 몇 개를 <b>리터럴로</b> 박아 둔다.
 * 유도는 {@code infra/seed/hand-check/1.0.0.md} 에 사람이 적었다.
 *
 * <p><b>어긋나면 골든 파일을 고치지 않는다.</b> 요구사항 → 계산 근거 → 구현 순으로 재검토한다.
 */
class GoldenBaselineTest {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private final JsonNode twin = read("golden/financial-twin.json");
	private final JsonNode baseline = read("golden/baseline-result.json");

	private final SimulationEngine engine = new SimulationEngine();

	// ────────────────────────────────────────────────────────────
	// 손검산 앵커 (hand-check.md §3, §5, §6)

	@Test
	@DisplayName("손검산 앵커 — Twin 시작 잔액 18,007,900원 = 현금성 계좌 2개 합 (hand-check.md §3)")
	void anchorOpeningBalance() {
		// 15,549,700(주거래) + 2,458,200(여유자금). 부채는 더하지 않는다 (BR-031).
		assertThat(twin.path("openingBalance").asLong()).isEqualTo(18_007_900L);
		assertThat(twin.path("minimumReserve").asLong()).isEqualTo(5_000_000L);
	}

	@Test
	@DisplayName("손검산 앵커 — 월단위 첫 구간 종료 잔액 22,003,600원 (hand-check.md §5)")
	void anchorFirstMonthlyBucket() {
		// 18,007,900 + 23,441,600 - 19,445,900 = 22,003,600
		CashflowTimeline.Point first = run(List.of(), monthlyAxis()).timeline().points().get(0);

		assertThat(first.date()).isEqualTo(LocalDate.of(2026, 9, 1));
		assertThat(first.openingBalance().won()).isEqualTo(18_007_900L);
		assertThat(first.inflow().won()).isEqualTo(23_441_600L);
		assertThat(first.outflow().won()).isEqualTo(19_445_900L);
		assertThat(first.closingBalance().won()).isEqualTo(22_003_600L);
	}

	@Test
	@DisplayName("손검산 앵커 — 월단위 Baseline 판정 (hand-check.md §6)")
	void anchorMonthlyJudgements() {
		SimulationOutcome outcome = run(List.of(), monthlyAxis());

		assertThat(outcome.timeline().lowestPoint().closingBalance().won()).isEqualTo(-2_117_500L);
		assertThat(outcome.timeline().lowestPoint().date()).isEqualTo(LocalDate.of(2027, 3, 1));
		// 안전마진 = 최저 잔액 - 최소 유지 잔액 = -2,117,500 - 5,000,000
		assertThat(outcome.safetyMargin().amount().won()).isEqualTo(-7_117_500L);
		// 최대 부족액 = |최저 잔액| (FR-SIM-008)
		assertThat(outcome.maximumShortfall().won()).isEqualTo(2_117_500L);

		CashGap gap = outcome.cashGapIfAny().orElseThrow();
		assertThat(gap.firstOccurredOn()).isEqualTo(LocalDate.of(2027, 2, 1));
		assertThat(gap.recoveredOn()).isEqualTo(LocalDate.of(2027, 6, 1));

		ReserveBreach breach = outcome.reserveBreachIfAny().orElseThrow();
		assertThat(breach.firstOccurredOn()).isEqualTo(LocalDate.of(2026, 11, 1));
		assertThat(breach.recoveredOn()).isEqualTo(LocalDate.of(2027, 7, 1));

		// 위반이 Gap 보다 먼저 온다. 둘을 하나로 합치면 이 순서가 사라진다.
		assertThat(breach.firstOccurredOn()).isBefore(gap.firstOccurredOn());
	}

	@Test
	@DisplayName("손검산 앵커 — 일단위 Baseline 은 최저 17,628,700원이고 경고가 없다 (hand-check.md §6)")
	void anchorDailyJudgements() {
		SimulationOutcome outcome = run(List.of(), dailyAxis());

		assertThat(outcome.timeline().points()).hasSize(30);
		assertThat(outcome.timeline().lowestPoint().closingBalance().won()).isEqualTo(17_628_700L);
		assertThat(outcome.timeline().lowestPoint().date()).isEqualTo(LocalDate.of(2026, 9, 10));
		assertThat(outcome.safetyMargin().amount().won()).isEqualTo(12_628_700L);
		assertThat(outcome.cashGapIfAny()).isEmpty();
		assertThat(outcome.reserveBreachIfAny()).isEmpty();
	}

	// ────────────────────────────────────────────────────────────
	// 축 계약

	@Test
	@DisplayName("월단위 축은 기준월을 포함한 12칸이다 — 30일 뒤에 붙이지 않는다 (FR-TWIN-007)")
	void monthlyAxisIncludesBaseMonthAndSpansTwelveBuckets() {
		List<CashflowTimeline.Point> points = run(List.of(), monthlyAxis()).timeline().points();

		assertThat(points).hasSize(12);
		assertThat(points.get(0).date()).isEqualTo(LocalDate.of(2026, 9, 1));
		assertThat(points.get(11).date()).isEqualTo(LocalDate.of(2027, 8, 1));
		assertThat(points).allSatisfy(point ->
				assertThat(point.granularity()).isEqualTo(PlanningPeriod.Granularity.MONTHLY));
		assertThat(monthlyAxis().endDate()).isEqualTo(LocalDate.of(2027, 8, 31));
	}

	@Test
	@DisplayName("일단위 축은 기준일부터 30일이고 기준월 안에서 끝난다 (FR-SIM-003)")
	void dailyAxisCoversThirtyDaysFromBaseDate() {
		assertThat(dailyAxis().endDate()).isEqualTo(LocalDate.of(2026, 9, 30));
		assertThat(run(List.of(), dailyAxis()).timeline().points()).allSatisfy(point ->
				assertThat(point.granularity()).isEqualTo(PlanningPeriod.Granularity.DAILY));
	}

	// ────────────────────────────────────────────────────────────
	// 골든 전체 대조

	@Test
	@DisplayName("두 축의 타임라인이 골든 정답과 구간마다 원 단위로 같다 (NFR-002)")
	void bothTimelinesMatchGolden() {
		for (String axis : List.of("daily", "monthly")) {
			SimulationOutcome outcome = run(List.of(), periodOf(axis));
			JsonNode expected = baseline.path(axis).path("timeline");

			assertThat(outcome.timeline().points()).as("%s 구간 수", axis).hasSize(expected.size());

			for (int i = 0; i < expected.size(); i++) {
				CashflowTimeline.Point actual = outcome.timeline().points().get(i);
				JsonNode want = expected.get(i);
				String at = axis + " " + want.path("date").asText();

				assertThat(actual.date()).as("%s 시작일", at)
						.isEqualTo(LocalDate.parse(want.path("date").asText()));
				assertThat(actual.granularity().name()).as("%s 단위", at)
						.isEqualTo(want.path("granularity").asText());
				assertThat(actual.openingBalance().won()).as("%s 시작 잔액", at)
						.isEqualTo(want.path("openingBalance").asLong());
				assertThat(actual.inflow().won()).as("%s 유입", at)
						.isEqualTo(want.path("inflow").asLong());
				assertThat(actual.outflow().won()).as("%s 유출", at)
						.isEqualTo(want.path("outflow").asLong());
				assertThat(actual.closingBalance().won()).as("%s 종료 잔액", at)
						.isEqualTo(want.path("closingBalance").asLong());
			}
		}
	}

	@Test
	@DisplayName("두 축의 최저 잔액·안전마진·Cash Gap·최소 유지 잔액 위반이 골든 정답과 같다")
	void bothAxisJudgementsMatchGolden() {
		for (String axis : List.of("daily", "monthly")) {
			assertOutcomeMatches(run(List.of(), periodOf(axis)), baseline.path(axis), "baseline " + axis);
		}
	}

	@Test
	@DisplayName("Baseline 월단위 축에 Cash Gap 과 최소 유지 잔액 위반이 각각 있다 (FR-DATA-021 시연 재현)")
	void baselineReproducesWarningFlows() {
		SimulationOutcome outcome = run(List.of(), monthlyAxis());

		assertThat(outcome.cashGapIfAny()).as("Cash Gap 이 없으면 경고 화면을 시연할 수 없다").isPresent();
		assertThat(outcome.reserveBreachIfAny()).as("위반이 없으면 안전마진 경고를 시연할 수 없다").isPresent();
		assertThat(outcome.maximumShortfall().won()).isPositive();
	}

	@Test
	@DisplayName("같은 입력을 두 번 계산해도 원 단위까지 같다 (NFR-001)")
	void repeatedRunsAreIdentical() {
		SimulationOutcome first = run(List.of(), monthlyAxis());
		SimulationOutcome second = run(List.of(), monthlyAxis());

		assertThat(second.timeline()).isEqualTo(first.timeline());
		assertThat(second.cashGap()).isEqualTo(first.cashGap());
		assertThat(second.reserveBreach()).isEqualTo(first.reserveBreach());
		assertThat(second.safetyMargin()).isEqualTo(first.safetyMargin());
	}

	@Test
	@DisplayName("Cash Gap 과 최소 유지 잔액 위반을 섞지 않는다 — 음수 구간은 위반이 아니라 Gap 이다 (FR-SIM-006)")
	void cashGapAndReserveBreachAreJudgedSeparately() {
		Money minimumReserve = Money.of(twin.path("minimumReserve").asLong());

		for (String axis : List.of("daily", "monthly")) {
			for (CashflowTimeline.Point point : run(List.of(), periodOf(axis)).timeline().points()) {
				if (point.closingBalance().isNegative()) {
					assertThat(point.isReserveBreach(minimumReserve))
							.as("%s 는 음수라 Cash Gap 이다", point.date()).isFalse();
				}
			}
		}
	}

	/** 시나리오 사례마다 축별로 별도 테스트가 뜬다 — 어디가 깨졌는지 이름으로 바로 보인다. */
	@TestFactory
	@DisplayName("골든 시나리오 사례 (FR-BT-002)")
	List<DynamicTest> scenarioCasesMatchGolden() {
		JsonNode inputs = read("golden/scenario-inputs.json").path("cases");
		JsonNode results = read("golden/scenario-results.json").path("cases");

		List<DynamicTest> tests = new ArrayList<>();
		for (JsonNode input : inputs) {
			if (!"SCENARIO".equals(input.path("kind").asText())) {
				continue;
			}
			String caseId = input.path("caseId").asText();
			JsonNode expected = caseOf(results, caseId);
			List<CashflowEntry> entries = entriesOf(input.path("entries"));

			for (String axis : List.of("daily", "monthly")) {
				tests.add(DynamicTest.dynamicTest(
						caseId + " [" + axis + "] " + input.path("title").asText(),
						() -> assertOutcomeMatches(run(entries, periodOf(axis)),
								expected.path(axis), caseId + " " + axis)));
			}
		}
		assertThat(tests).as("SCENARIO 사례가 하나도 없다").isNotEmpty();
		return tests;
	}

	@Test
	@DisplayName("CASE-09 는 월중 Cash Gap 이라 일단위에서만 보인다 (hand-check.md §7)")
	void anchorMidMonthCashGapAppearsOnlyInDailyAxis() {
		List<CashflowEntry> entries = entriesOf(scenarioEntries("CASE-09-MIDMONTH-CASHGAP"));

		// 17,628,700(09-12 baseline) - 19,000,000 = -1,371,300
		SimulationOutcome daily = run(entries, dailyAxis());
		CashGap gap = daily.cashGapIfAny().orElseThrow();
		assertThat(gap.firstOccurredOn()).isEqualTo(LocalDate.of(2026, 9, 12));
		assertThat(gap.recoveredOn()).isEqualTo(LocalDate.of(2026, 9, 16));
		assertThat(daily.timeline().lowestPoint().closingBalance().won()).isEqualTo(-1_371_300L);

		// 09-29 에 회수하므로 월 합계는 그대로다 — 월단위 축에서는 Baseline 과 같다.
		assertThat(run(entries, monthlyAxis()).timeline().lowestPoint().closingBalance().won())
				.isEqualTo(-2_117_500L);
	}

	@Test
	@DisplayName("CASE-10 은 최소 유지 잔액 위반이지 Cash Gap 이 아니다 (hand-check.md §7)")
	void anchorReserveBreachWithoutCashGap() {
		List<CashflowEntry> entries = entriesOf(scenarioEntries("CASE-10-RESERVE-BREACH"));
		SimulationOutcome daily = run(entries, dailyAxis());

		// 22,240,700(09-04 baseline) - 17,500,000 = 4,740,700 → 0 이상 5,000,000 미만
		ReserveBreach breach = daily.reserveBreachIfAny().orElseThrow();
		assertThat(breach.firstOccurredOn()).isEqualTo(LocalDate.of(2026, 9, 4));
		assertThat(breach.recoveredOn()).isEqualTo(LocalDate.of(2026, 9, 9));
		// 최저 128,700 원 — 0 이상이므로 Cash Gap 이 아니다
		assertThat(daily.timeline().lowestPoint().closingBalance().won()).isEqualTo(128_700L);
		assertThat(daily.cashGapIfAny()).isEmpty();
	}

	// ────────────────────────────────────────────────────────────
	// runDaily 골든 대조 (BE-021, Spec 2026-09-10-daily-cashflow-engine §테스트 기준)

	@Test
	@DisplayName("runDaily 30칸 전체가 골든 정답과 원 단위로 같다 (Baseline)")
	void runDailyMatchesGoldenBaselineRowByRow() {
		DailyLedger ledger = runDaily(List.of());
		JsonNode expectedDays = baseline.path("daily").path("timeline");

		assertThat(ledger.days()).hasSize(expectedDays.size());
		for (int i = 0; i < expectedDays.size(); i++) {
			DailyLedger.Day actual = ledger.days().get(i);
			JsonNode want = expectedDays.get(i);
			String at = "runDaily baseline " + want.path("date").asText();

			assertThat(actual.date()).as("%s 날짜", at).isEqualTo(LocalDate.parse(want.path("date").asText()));
			assertThat(actual.startingBalance().won()).as("%s 시작 잔액", at)
					.isEqualTo(want.path("openingBalance").asLong());
			assertThat(actual.cashIn().won()).as("%s 유입", at).isEqualTo(want.path("inflow").asLong());
			assertThat(actual.cashOut().won()).as("%s 유출", at).isEqualTo(want.path("outflow").asLong());
			assertThat(actual.endingBalance().won()).as("%s 종료 잔액", at)
					.isEqualTo(want.path("closingBalance").asLong());
		}

		assertDailyRiskMatches(ledger.risk(), baseline.path("daily"),
				Money.of(twin.path("minimumReserve").asLong()), "runDaily baseline");
	}

	@Test
	@DisplayName("runDaily CASE-09 — 월중 Cash Gap 2026-09-12 → 2026-09-16, 최저 -1,371,300원 (hand-check.md §7)")
	void runDailyCase09CashGapMatchesGolden() {
		DailyLedger ledger = runDaily(entriesOf(scenarioEntries("CASE-09-MIDMONTH-CASHGAP")));
		JsonNode expected = caseOf(read("golden/scenario-results.json").path("cases"),
				"CASE-09-MIDMONTH-CASHGAP").path("daily");

		assertThat(ledger.risk().cashGapRecoveryAt())
				.isEqualTo(dateOrNull(expected.path("cashGap").path("recoveredOn")));
		assertThat(ledger.risk().minimumBalance().won())
				.isEqualTo(expected.path("lowestPoint").path("closingBalance").asLong());
		assertThat(ledger.risk().minimumBalanceAt())
				.isEqualTo(LocalDate.parse(expected.path("lowestPoint").path("date").asText()));

		// firstCashGapAt·firstReserveBreachAt 은 golden 의 cashGap/reserveBreach 필드를 그대로
		// 재사용하지 않고 hand-check.md §7 의 유도를 리터럴로 박는다.
		//
		// golden(scenario-results.json)의 reserveBreach.firstOccurredOn = 2026-09-16 은
		// "음수 구간은 위반이 아니라 Gap"(개정 전 BR-006, CashflowTimeline.Point.isReserveBreach)
		// 규칙으로 생성됐다. 이 Spec 이 구현하는 개정 BR-006/FR-SIM-006(2026-09-10 요구사항
		// 개정, docs/요구사항 정의서.md)은 "미만이면 위반"이라 음수인 09-12~09-15 도 위반에
		// 포함되고, firstReserveBreachAt 은 firstCashGapAt 과 같은 09-12 여야 한다.
		//
		// 골든을 지금 고치지 않는 이유: 생성기(infra/seed/tools/generate_seed.py)가 개정 전
		// 규칙으로 만들어졌고, 그 파일은 INF-003(MR !56)이 이미 Develop 에 병합했다. BE-023 이
		// 두 축을 통합할 때 golden 재생성과 함께 정리한다 — 그 전까지는 이 리터럴이 근거다.
		assertThat(ledger.risk().firstCashGapAt()).as("hand-check.md §7 CASE-09")
				.isEqualTo(LocalDate.of(2026, 9, 12));
		assertThat(ledger.risk().firstReserveBreachAt())
				.as("개정 BR-006 — 음수 구간도 위반에 포함해 Gap 과 같은 날")
				.isEqualTo(LocalDate.of(2026, 9, 12));

		// reserveRecoveryAt 은 golden 의 reserveBreach.recoveredOn(2026-09-29) 과 신구 규칙에서
		// 값이 같다 — firstReserveBreachAt 이 09-12 로 당겨져도, 09-12~09-15 는 모두 여전히
		// minimumReserve 미만(Gap 구간)이라 "처음 기준 이상으로 회복하는 날"은 그대로 09-29 다.
		assertThat(ledger.risk().reserveRecoveryAt())
				.isEqualTo(dateOrNull(expected.path("reserveBreach").path("recoveredOn")));
	}

	@Test
	@DisplayName("runDaily CASE-10 — 위반 2026-09-04 → 2026-09-09, Cash Gap 없음, 최저 128,700원 (hand-check.md §7)")
	void runDailyCase10ReserveBreachMatchesGolden() {
		DailyLedger ledger = runDaily(entriesOf(scenarioEntries("CASE-10-RESERVE-BREACH")));
		JsonNode expected = caseOf(read("golden/scenario-results.json").path("cases"),
				"CASE-10-RESERVE-BREACH").path("daily");

		// CASE-10 은 음수 구간이 없어(최저 128,700원 양수) 개정 전/후 BR-006 판정이 같다.
		assertDailyRiskMatches(ledger.risk(), expected, Money.of(twin.path("minimumReserve").asLong()),
				"runDaily CASE-10");
		assertThat(ledger.risk().firstCashGapAt()).isNull();
	}

	@Test
	@DisplayName("runDaily 도 같은 입력을 두 번 계산하면 원 단위까지 같다 (NFR-001)")
	void runDailyRepeatedRunsAreIdentical() {
		List<CashflowEntry> entries = entriesOf(scenarioEntries("CASE-09-MIDMONTH-CASHGAP"));
		assertThat(runDaily(entries).risk()).isEqualTo(runDaily(entries).risk());
	}

	// ────────────────────────────────────────────────────────────

	private PlanningPeriod dailyAxis() {
		return new PlanningPeriod(baseDate(), PlanningPeriod.DEFAULT_DAILY_DAYS, 0);
	}

	private PlanningPeriod monthlyAxis() {
		return new PlanningPeriod(baseDate(), 0, PlanningPeriod.DEFAULT_MONTHLY_MONTHS);
	}

	private PlanningPeriod periodOf(String axis) {
		return "daily".equals(axis) ? dailyAxis() : monthlyAxis();
	}

	private LocalDate baseDate() {
		return LocalDate.parse(baseline.path("engineContract").path("baseDate").asText());
	}

	private SimulationOutcome run(List<CashflowEntry> scenarioEntries, PlanningPeriod period) {
		TwinSnapshot snapshot = new TwinSnapshot(
				twin.path("storeId").asLong(),
				twin.path("twinVersion").asLong(),
				Money.of(twin.path("openingBalance").asLong()),
				Money.of(twin.path("minimumReserve").asLong()),
				entriesOf(twin.path("entries")));

		return engine.run(snapshot, period, scenarioEntries);
	}

	private DailyLedger runDaily(List<CashflowEntry> scenarioEntries) {
		List<CashflowEntry> entries = new ArrayList<>(entriesOf(twin.path("entries")));
		entries.addAll(scenarioEntries);

		DailyLedgerInput input = new DailyLedgerInput(
				twin.path("storeId").asLong(),
				twin.path("twinVersion").asLong(),
				baseDate(),
				LocalDate.parse(twin.path("asOfDate").asText()),
				Money.of(twin.path("openingBalance").asLong()),
				Money.of(twin.path("minimumReserve").asLong()),
				"HIGH",
				List.of(),
				entries);

		return engine.runDaily(input);
	}

	private static void assertDailyRiskMatches(
			DailyRisk risk, JsonNode expectedDaily, Money expectedMinimumReserve, String label) {
		assertThat(risk.minimumReserveAmount()).as("%s minimumReserveAmount", label)
				.isEqualTo(expectedMinimumReserve);

		JsonNode lowest = expectedDaily.path("lowestPoint");
		assertThat(risk.minimumBalance().won()).as("%s 최저 잔액", label)
				.isEqualTo(lowest.path("closingBalance").asLong());
		assertThat(risk.minimumBalanceAt()).as("%s 최저 잔액 시점", label)
				.isEqualTo(LocalDate.parse(lowest.path("date").asText()));

		JsonNode margin = expectedDaily.path("safetyMargin");
		assertThat(risk.minimumReserveMargin().won()).as("%s 최소 유지 마진", label)
				.isEqualTo(margin.path("amount").asLong());

		JsonNode gap = expectedDaily.path("cashGap");
		if (gap.isNull() || gap.isMissingNode()) {
			assertThat(risk.firstCashGapAt()).as("%s Cash Gap 없음", label).isNull();
			assertThat(risk.cashGapRecoveryAt()).as("%s Cash Gap 없으니 회복 시점도 없음", label).isNull();
			assertThat(risk.maximumShortfall()).as("%s Cash Gap 없으면 최대 부족액 0원", label)
					.isEqualTo(Money.ZERO);
		} else {
			assertThat(risk.firstCashGapAt()).as("%s Cash Gap 시작", label)
					.isEqualTo(LocalDate.parse(gap.path("firstOccurredOn").asText()));
			assertThat(risk.maximumShortfall().won()).as("%s 최대 부족액", label)
					.isEqualTo(gap.path("maximumShortfall").asLong());
			assertThat(risk.cashGapRecoveryAt()).as("%s Cash Gap 회복 시점", label)
					.isEqualTo(dateOrNull(gap.path("recoveredOn")));
		}

		JsonNode breach = expectedDaily.path("reserveBreach");
		if (breach.isNull() || breach.isMissingNode()) {
			assertThat(risk.firstReserveBreachAt()).as("%s 위반 없음", label).isNull();
			assertThat(risk.reserveRecoveryAt()).as("%s 위반 없으니 회복 시점도 없음", label).isNull();
		} else {
			assertThat(risk.firstReserveBreachAt()).as("%s 위반 시작", label)
					.isEqualTo(LocalDate.parse(breach.path("firstOccurredOn").asText()));
			assertThat(risk.reserveRecoveryAt()).as("%s 위반 회복 시점", label)
					.isEqualTo(dateOrNull(breach.path("recoveredOn")));
		}
	}

	private JsonNode scenarioEntries(String caseId) {
		return caseOf(read("golden/scenario-inputs.json").path("cases"), caseId).path("entries");
	}

	private static void assertOutcomeMatches(SimulationOutcome outcome, JsonNode expected, String label) {
		JsonNode lowest = expected.path("lowestPoint");
		assertThat(outcome.timeline().lowestPoint().closingBalance().won())
				.as("%s 최저 잔액", label).isEqualTo(lowest.path("closingBalance").asLong());
		assertThat(outcome.timeline().lowestPoint().date())
				.as("%s 최저 잔액 시점", label).isEqualTo(LocalDate.parse(lowest.path("date").asText()));

		JsonNode margin = expected.path("safetyMargin");
		assertThat(outcome.safetyMargin().amount().won())
				.as("%s 안전마진", label).isEqualTo(margin.path("amount").asLong());
		assertThat(outcome.safetyMargin().lowestBalance().won())
				.as("%s 안전마진 기준 최저 잔액", label).isEqualTo(margin.path("lowestBalance").asLong());
		assertThat(outcome.safetyMargin().lowestBalanceOn())
				.as("%s 안전마진 기준 시점", label)
				.isEqualTo(LocalDate.parse(margin.path("lowestBalanceOn").asText()));

		JsonNode gap = expected.path("cashGap");
		if (gap.isNull() || gap.isMissingNode()) {
			assertThat(outcome.cashGapIfAny()).as("%s Cash Gap 없음", label).isEmpty();
		} else {
			CashGap actual = outcome.cashGapIfAny().orElseThrow(
					() -> new AssertionError(label + " 에 Cash Gap 이 있어야 한다"));
			assertThat(actual.firstOccurredOn()).as("%s Cash Gap 시작", label)
					.isEqualTo(LocalDate.parse(gap.path("firstOccurredOn").asText()));
			assertThat(actual.maximumShortfall().won()).as("%s 최대 부족액", label)
					.isEqualTo(gap.path("maximumShortfall").asLong());
			assertThat(actual.recoveredOn()).as("%s Cash Gap 회복 시점", label)
					.isEqualTo(dateOrNull(gap.path("recoveredOn")));
		}

		JsonNode breach = expected.path("reserveBreach");
		if (breach.isNull() || breach.isMissingNode()) {
			assertThat(outcome.reserveBreachIfAny()).as("%s 최소 유지 잔액 위반 없음", label).isEmpty();
		} else {
			ReserveBreach actual = outcome.reserveBreachIfAny().orElseThrow(
					() -> new AssertionError(label + " 에 최소 유지 잔액 위반이 있어야 한다"));
			assertThat(actual.firstOccurredOn()).as("%s 위반 시작", label)
					.isEqualTo(LocalDate.parse(breach.path("firstOccurredOn").asText()));
			assertThat(actual.minimumReserve().won()).as("%s 최소 유지 잔액", label)
					.isEqualTo(breach.path("minimumReserve").asLong());
			assertThat(actual.recoveredOn()).as("%s 위반 회복 시점", label)
					.isEqualTo(dateOrNull(breach.path("recoveredOn")));
		}
	}

	private static List<CashflowEntry> entriesOf(JsonNode node) {
		List<CashflowEntry> entries = new ArrayList<>();
		for (JsonNode entry : node) {
			entries.add(new CashflowEntry(
					LocalDate.parse(entry.path("date").asText()),
					Money.of(entry.path("amount").asLong()),
					CashflowEntry.Origin.valueOf(entry.path("origin").asText())));
		}
		return entries;
	}

	private static JsonNode caseOf(JsonNode cases, String caseId) {
		for (JsonNode node : cases) {
			if (caseId.equals(node.path("caseId").asText())) {
				return node;
			}
		}
		throw new AssertionError("골든 파일에 사례가 없다: " + caseId);
	}

	private static LocalDate dateOrNull(JsonNode node) {
		return node.isNull() || node.isMissingNode() ? null : LocalDate.parse(node.asText());
	}

	private static JsonNode read(String relativePath) {
		String location = "seed/1.0.0/" + relativePath;
		try (InputStream in = GoldenBaselineTest.class.getClassLoader().getResourceAsStream(location)) {
			if (in == null) {
				throw new AssertionError(
						"classpath 에 골든 픽스처가 없다: " + location
								+ " — 빌드가 infra/seed 를 복사했는지 확인한다");
			}
			return MAPPER.readTree(in);
		} catch (IOException e) {
			throw new UncheckedIOException(location, e);
		}
	}
}
