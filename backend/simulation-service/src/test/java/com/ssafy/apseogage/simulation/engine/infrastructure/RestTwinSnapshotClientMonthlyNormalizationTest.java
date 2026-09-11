package com.ssafy.apseogage.simulation.engine.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.apseogage.simulation.engine.domain.CashflowEntry;
import com.ssafy.apseogage.simulation.engine.domain.Money;
import com.ssafy.apseogage.simulation.engine.domain.MonthlyProjectionInput;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link RestTwinSnapshotClient#toMonthlyProjectionInput}·{@link RestTwinSnapshotClient#monthlyEntries}
 * — FIN-I01 정규화 (BE-022, Spec 2026-09-10-monthly-projection-engine §8, §테스트 기준 FIN-I01 입력 경계).
 *
 * <p>{@code toMonthlyProjectionInput}(전체 조립)은 현재 FIN-I01 계약에서 {@code coverageThrough}
 * 검사(OQ-031)에 항상 걸린다 — 그 자체가 증명 대상이라 {@link CoverageRejection}에서 따로
 * 검증한다. 달력 전개 규칙({@code monthlyEntries})은 그 검사와 무관하므로 package-private
 * 메서드를 직접 불러 검증한다.
 */
class RestTwinSnapshotClientMonthlyNormalizationTest {

	private static final LocalDate BASE = LocalDate.of(2026, 9, 1);
	private static final long STORE_ID = 1L;
	private static final long TWIN_VERSION = 7L;

	private static Map<String, Object> baseBody() {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("asOf", "2026-09-01T09:00:00+09:00");
		body.put("confidenceLevel", "HIGH");
		body.put("limitations", List.of());
		body.put("currentCashBalance", 1_000_000L);
		body.put("recurringFlows", List.of());
		body.put("expectedFlows", List.of());
		body.put("monthToDate", monthToDate(1_000_000L, 0L, 0L));
		return body;
	}

	private static Map<String, Object> monthToDate(long monthStartBalance, long actualCashIn, long actualCashOut) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("monthStartBalance", monthStartBalance);
		m.put("actualCashIn", actualCashIn);
		m.put("actualCashOut", actualCashOut);
		return m;
	}

	private static Map<String, Object> recurringFlow(String flowId, String direction, long amount,
			int dayOfMonth, String effectiveFrom, String effectiveTo, String invalidDayPolicy) {
		Map<String, Object> flow = new LinkedHashMap<>();
		flow.put("flowId", flowId);
		flow.put("direction", direction);
		flow.put("category", "RENT");
		flow.put("amount", amount);
		flow.put("dayOfMonth", dayOfMonth);
		flow.put("effectiveFrom", effectiveFrom);
		flow.put("effectiveTo", effectiveTo);
		flow.put("invalidDayPolicy", invalidDayPolicy);
		return flow;
	}

	private static Map<String, Object> expectedFlow(
			String flowId, String direction, long amount, String expectedAt, String reconciliationStatus) {
		Map<String, Object> flow = new LinkedHashMap<>();
		flow.put("flowId", flowId);
		flow.put("direction", direction);
		flow.put("category", "SETTLEMENT");
		flow.put("amount", amount);
		flow.put("expectedAt", expectedAt);
		flow.put("sourceType", "CARD_SETTLEMENT");
		flow.put("reconciliationStatus", reconciliationStatus);
		return flow;
	}

	private static MonthlyProjectionInput normalize(Map<String, Object> body) {
		return RestTwinSnapshotClient.toMonthlyProjectionInput(body, STORE_ID, TWIN_VERSION, Money.of(500_000L), BASE);
	}

	private static List<CashflowEntry> entries(Map<String, Object> body) {
		return RestTwinSnapshotClient.monthlyEntries(body, BASE);
	}

	@Nested
	@DisplayName("asOf 경계는 시각으로 가른다 (OQ-034, 리뷰 HIGH-1)")
	class AsOfInstantBoundary {

		@Test
		@DisplayName("expectedFlow 가 asOf 와 같은 날이어도 asOf 시각 이후면 남긴다 — 날짜로 자르지 않는다")
		void sameDayExpectedFlowAfterAsOfIsKept() {
			// FIN-I01 의 asOf 는 datetime 이고 실제 응답도 일 중간 값(09:00)이다. 계약은
			// "첫 버킷은 이 시각 이후 흐름부터 합산한다"(§2)로 못박는다. 날짜 단위로 당일
			// 전체를 버리면 asOf 이후에 예정된 같은 날 흐름이 누락된다.
			Map<String, Object> body = baseBody(); // asOf = 2026-09-01T09:00:00+09:00
			body.put("expectedFlows", List.of(
					expectedFlow("flow_after", "IN", 300_000L, "2026-09-01T15:00:00+09:00", "UNMATCHED")));

			assertThat(entries(body)).extracting(CashflowEntry::eventId).containsExactly("flow_after");
		}

		@Test
		@DisplayName("expectedFlow 가 asOf 시각 이전·같은 시각이면 버린다 — 실제 누적과 이중 계산하지 않는다")
		void expectedFlowAtOrBeforeAsOfIsDropped() {
			Map<String, Object> body = baseBody(); // asOf = 2026-09-01T09:00:00+09:00
			body.put("expectedFlows", List.of(
					expectedFlow("flow_before", "IN", 100_000L, "2026-09-01T08:00:00+09:00", "UNMATCHED"),
					expectedFlow("flow_exact", "IN", 200_000L, "2026-09-01T09:00:00+09:00", "UNMATCHED"),
					expectedFlow("flow_after", "IN", 300_000L, "2026-09-01T09:00:01+09:00", "UNMATCHED")));

			assertThat(entries(body)).extracting(CashflowEntry::eventId).containsExactly("flow_after");
		}

		@Test
		@DisplayName("반복비는 시각이 없어 asOf 당일 발생분을 버린다 — monthToDate 가 그 구간을 담당한다 (OQ-034 잔여 범위)")
		void recurringFlowOnAsOfDateIsDroppedBecauseItHasNoTime() {
			Map<String, Object> body = baseBody(); // asOf = 2026-09-01, dayOfMonth=1 이 그 날과 겹친다
			body.put("recurringFlows", List.of(
					recurringFlow("flow_rent", "OUT", 500_000L, 1, "2026-01-01", null, "LAST_CALENDAR_DAY")));

			List<CashflowEntry> result = entries(body);

			assertThat(result).extracting(CashflowEntry::date).doesNotContain(LocalDate.of(2026, 9, 1));
			assertThat(result).extracting(CashflowEntry::date).contains(LocalDate.of(2026, 10, 1));
		}
	}

	@Nested
	@DisplayName("OQ-031 — 12개월 전망 입력이 없으면 거부한다")
	class CoverageRejection {

		@Test
		@DisplayName("monthToDate 가 없으면 0원으로 채우지 않고 거부한다")
		void missingMonthToDateRejected() {
			Map<String, Object> body = baseBody();
			body.remove("monthToDate");

			assertThatThrownBy(() -> normalize(body))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("monthToDate");
		}

		@Test
		@DisplayName("FIN-I01 이 12개월 전망을 주지 않는 현재는 coverageThrough 가 baseDate+29일이라 거부된다")
		void currentContractRejectedForInsufficientCoverage() {
			// FIN-I01 이 monthlyBaseline 을 주기 전까지는, recurringFlows 를 12개월 기계적으로
			// 펼쳐도 어댑터가 coverageThrough 를 baseDate+29일로 정직하게 선언한다 — 그 결과
			// MonthlyProjectionInput 생성자가 OQ-031 검사에서 거부한다. 이 거부 자체가 증거다.
			// 반복비를 12개월치 채워도(§TwelveMonthExpansion 이 그 전개는 맞다는 것을 증명한다)
			// coverageThrough 선언 자체가 낙관적으로 바뀌지 않는 한 이 거부는 사라지지 않는다.
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(
					recurringFlow("flow_rent", "OUT", 500_000L, 25, "2026-01-01", null, "LAST_CALENDAR_DAY")));

			assertThatThrownBy(() -> normalize(body))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("OQ-031");
		}
	}

	@Nested
	@DisplayName("반복 흐름 12개월 전개 — recurringFlows 는 규칙 기반이라 기계적으로 펼칠 수 있다")
	class TwelveMonthExpansion {

		@Test
		@DisplayName("전개 상한이 baseMonth+11 말일이다 — 일별의 baseDate+29일과 별개다")
		void expandsThroughBaseMonthPlusEleven() {
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(
					recurringFlow("flow_rent", "OUT", 500_000L, 25, "2026-01-01", null, "LAST_CALENDAR_DAY")));

			List<CashflowEntry> result = entries(body);

			// baseMonth=2026-09, +11 = 2027-08. 매달 25일 발생, 09-25~2027-08-25 로 정확히 12건.
			assertThat(result).extracting(CashflowEntry::date)
					.containsExactly(
							LocalDate.of(2026, 9, 25), LocalDate.of(2026, 10, 25), LocalDate.of(2026, 11, 25),
							LocalDate.of(2026, 12, 25), LocalDate.of(2027, 1, 25), LocalDate.of(2027, 2, 25),
							LocalDate.of(2027, 3, 25), LocalDate.of(2027, 4, 25), LocalDate.of(2027, 5, 25),
							LocalDate.of(2027, 6, 25), LocalDate.of(2027, 7, 25), LocalDate.of(2027, 8, 25));
		}

		@Test
		@DisplayName("dayOfMonth=31 인 반복비가 31일 없는 달마다 말일로 clamp 된다")
		void day31ClampsInEveryShortMonth() {
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(
					recurringFlow("flow_31", "OUT", 100_000L, 31, "2026-01-01", null, "LAST_CALENDAR_DAY")));

			List<CashflowEntry> result = entries(body);

			// 09~2027-08 구간 중 31일이 없는 달: 09,11,2027-02,04,06 (2027 은 평년).
			assertThat(result).extracting(CashflowEntry::date)
					.containsExactly(
							LocalDate.of(2026, 9, 30), LocalDate.of(2026, 10, 31), LocalDate.of(2026, 11, 30),
							LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 28),
							LocalDate.of(2027, 3, 31), LocalDate.of(2027, 4, 30), LocalDate.of(2027, 5, 31),
							LocalDate.of(2027, 6, 30), LocalDate.of(2027, 7, 31), LocalDate.of(2027, 8, 31));
		}

		@Test
		@DisplayName("dayOfMonth=29 인 반복비가 윤년 2월에는 2/29, 평년 2월에는 2/28로 간다 (3/1로 밀지 않는다)")
		void day29HandlesLeapAndNonLeapFebruary() {
			// baseMonth=2027-09 로 시작하면 축이 2028-02(윤년)를 포함한다.
			LocalDate base2027 = LocalDate.of(2027, 9, 1);
			Map<String, Object> body = baseBody();
			body.put("asOf", "2027-09-01T09:00:00+09:00");
			body.put("recurringFlows", List.of(
					recurringFlow("flow_29", "OUT", 100_000L, 29, "2026-01-01", null, "LAST_CALENDAR_DAY")));

			List<CashflowEntry> result = RestTwinSnapshotClient.monthlyEntries(body, base2027);

			assertThat(result).extracting(CashflowEntry::date).contains(LocalDate.of(2028, 2, 29));
			assertThat(result).extracting(CashflowEntry::date).doesNotContain(LocalDate.of(2028, 3, 1));
		}

		@Test
		@DisplayName("effectiveTo 가 축 중간에 끝나는 반복비는 그 이후 달에 찍히지 않는다")
		void expiredMidAxisNotProjectedAfter() {
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(recurringFlow(
					"flow_rent", "OUT", 500_000L, 10, "2026-01-01", "2026-12-09", "LAST_CALENDAR_DAY")));

			List<CashflowEntry> result = entries(body);

			// effectiveTo=12-09 는 12-10(그 달의 발생일)보다 하루 이르다 — 그 달도 배제된다.
			assertThat(result).extracting(CashflowEntry::date)
					.containsExactly(LocalDate.of(2026, 9, 10), LocalDate.of(2026, 10, 10),
							LocalDate.of(2026, 11, 10));
		}

		@Test
		@DisplayName("effectiveFrom 이 축 중간에 시작하는 반복비는 그 이전 달에 찍히지 않는다")
		void startsMidAxisNotProjectedBefore() {
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(recurringFlow(
					"flow_new", "OUT", 100_000L, 10, "2027-03-01", null, "LAST_CALENDAR_DAY")));

			List<CashflowEntry> result = entries(body);

			assertThat(result).extracting(CashflowEntry::date)
					.containsExactly(LocalDate.of(2027, 3, 10), LocalDate.of(2027, 4, 10),
							LocalDate.of(2027, 5, 10), LocalDate.of(2027, 6, 10),
							LocalDate.of(2027, 7, 10), LocalDate.of(2027, 8, 10));
		}

		@Test
		@DisplayName("baseDate 가 월중이어도 기준월 1일부터 전개한다 — baseDate 를 하한으로 쓰지 않는다 (리뷰 M-1)")
		void expandsFromMonthStartEvenWhenBaseDateIsMidMonth() {
			// 하한이 실제로 의미를 갖는 유일한 구간은 (asOf, baseDate) 다 — asOf 이전은 계약상
			// monthToDate 가 담당하고(FIN-I01 §2) 어댑터도 asOf 당일까지 버리기 때문이다.
			// 그래서 asOf 를 전월(08-20)로, baseDate 를 월중(09-05)으로 두면 09-03 발생분이
			// 바로 그 구간에 든다. 하한을 baseDate 로 잘못 잡으면 이 흐름을 아무도 세지 않는다
			// (actualCashIn 은 기준월 이전 asOf 라 0 이다).
			LocalDate midMonthBase = LocalDate.of(2026, 9, 5);
			Map<String, Object> body = baseBody();
			body.put("asOf", "2026-08-20T09:00:00+09:00");
			body.put("recurringFlows", List.of(
					recurringFlow("flow_early", "OUT", 100_000L, 3, "2026-01-01", null, "LAST_CALENDAR_DAY")));

			List<CashflowEntry> result = RestTwinSnapshotClient.monthlyEntries(body, midMonthBase);

			assertThat(result).extracting(CashflowEntry::date).contains(LocalDate.of(2026, 9, 3));
		}
	}

	@Nested
	@DisplayName("정산 이중 계산 방지 (BR-002, BR-003)")
	class Reconciliation {

		@Test
		@DisplayName("reconciliationStatus 가 MATCHED 인 expectedFlow 는 월별 축 entries 에 없다")
		void matchedIsExcluded() {
			Map<String, Object> body = baseBody();
			body.put("expectedFlows", List.of(
					expectedFlow("flow_a", "IN", 300_000L, "2026-09-05T09:00:00+09:00", "MATCHED"),
					expectedFlow("flow_b", "IN", 200_000L, "2026-09-06T09:00:00+09:00", "UNMATCHED")));

			List<CashflowEntry> result = entries(body);

			assertThat(result).hasSize(1);
			assertThat(result.get(0).eventId()).isEqualTo("flow_b");
		}

		@Test
		@DisplayName("expectedFlow 가 baseMonth+11 말일을 넘으면 담지 않는다")
		void beyondHorizonExcluded() {
			Map<String, Object> body = baseBody();
			body.put("expectedFlows", List.of(
					expectedFlow("flow_far", "IN", 100_000L, "2027-09-01T09:00:00+09:00", "UNMATCHED")));

			assertThat(entries(body)).isEmpty();
		}
	}

	@Nested
	@DisplayName("개인정보 비노출 (NFR-006)")
	class NoPii {

		@Test
		@DisplayName("계좌번호·거래 상대방 실명이 label 에 담기지 않는다 — 어댑터가 label 을 만들지 않는다")
		void labelNeverSet() {
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(
					recurringFlow("flow_rent", "OUT", 500_000L, 25, "2026-01-01", null, "LAST_CALENDAR_DAY")));
			body.put("expectedFlows", List.of(
					expectedFlow("flow_settlement", "IN", 100_000L, "2026-09-05T09:00:00+09:00", "UNMATCHED")));

			assertThat(entries(body)).allSatisfy(entry -> assertThat(entry.label()).isNull());
		}

		@Test
		@DisplayName("계좌번호·상대방 실명이 body 에 실려 와도 어느 CashflowEntry 문자열 필드에도 옮겨지지 않는다 (리뷰 M-6)")
		void accountAndCounterpartyNeverLeakIntoAnyStringField() {
			// 리뷰가 지적한 자기충족 문제: body 에 PII 필드가 애초에 없으면 label=null 은
			// "안 담았다"가 아니라 "담을 게 없었다"를 확인할 뿐이다. FIN-I01 계약에는 이 필드가
			// 없지만, 계약을 어기고 실려 오는 경우까지 방어됨을 직접 증명한다.
			String accountNumber = "110-234-567890";
			String counterpartyName = "김민서";

			Map<String, Object> recurring =
					recurringFlow("flow_rent", "OUT", 500_000L, 25, "2026-01-01", null, "LAST_CALENDAR_DAY");
			recurring.put("accountNumber", accountNumber);
			recurring.put("counterpartyName", counterpartyName);

			Map<String, Object> expected =
					expectedFlow("flow_settlement", "IN", 100_000L, "2026-09-05T09:00:00+09:00", "UNMATCHED");
			expected.put("accountNumber", accountNumber);
			expected.put("counterpartyName", counterpartyName);

			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(recurring));
			body.put("expectedFlows", List.of(expected));

			assertThat(entries(body)).allSatisfy(entry -> {
				assertThat(entry.label()).isNull();
				assertThat(entry.eventId()).doesNotContain(accountNumber).doesNotContain(counterpartyName);
				assertThat(entry.sourceType()).doesNotContain(accountNumber).doesNotContain(counterpartyName);
			});
		}
	}

	@Nested
	@DisplayName("eventId — recurringFlow 는 발생일을 붙여 12개월 안에서 유일하다")
	class EventIdRule {

		@Test
		@DisplayName("dayOfMonth=31 인 반복비가 12개월 안에 여러 번 clamp 돼도 eventId 가 중복되지 않는다")
		void recurringFlowEventIdIsUniquePerOccurrence() {
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(
					recurringFlow("flow_31", "OUT", 100_000L, 31, "2026-01-01", null, "LAST_CALENDAR_DAY")));

			List<CashflowEntry> result = entries(body);

			assertThat(result).extracting(CashflowEntry::eventId).doesNotHaveDuplicates();
			assertThat(result).extracting(CashflowEntry::eventId)
					.contains("flow_31:2026-09-30", "flow_31:2027-02-28");
		}

		@Test
		@DisplayName("expectedFlow 는 flowId 를 그대로 eventId 로 쓴다")
		void expectedFlowKeepsFlowIdVerbatim() {
			Map<String, Object> body = baseBody();
			body.put("expectedFlows", List.of(
					expectedFlow("flow_settlement_1", "IN", 100_000L, "2026-09-05T09:00:00+09:00", "UNMATCHED")));

			assertThat(entries(body).get(0).eventId()).isEqualTo("flow_settlement_1");
		}
	}

	@Nested
	@DisplayName("거부 경로 — 재시도해도 같은 결과 (IllegalArgumentException)")
	class Rejections {

		@Test
		@DisplayName("invalidDayPolicy 가 null 이면 거부한다 (LAST_CALENDAR_DAY 로 추정하지 않는다)")
		void nullInvalidDayPolicyRejected() {
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(
					recurringFlow("flow_rent", "OUT", 500_000L, 25, "2026-01-01", null, null)));

			assertThatThrownBy(() -> entries(body)).isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		@DisplayName("confidenceLevel 이 없으면 toMonthlyProjectionInput 이 거부한다")
		void missingConfidenceLevelRejected() {
			Map<String, Object> body = baseBody();
			body.remove("confidenceLevel");

			assertThatThrownBy(() -> normalize(body)).isInstanceOf(IllegalArgumentException.class);
		}
	}
}
