package com.ssafy.apseogage.simulation.engine.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.apseogage.simulation.engine.domain.CashflowEntry;
import com.ssafy.apseogage.simulation.engine.domain.DailyLedgerInput;
import com.ssafy.apseogage.simulation.engine.domain.Money;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link RestTwinSnapshotClient#toDailyLedgerInput} — FIN-I01 정규화
 * (BE-021, Spec 2026-09-10-daily-cashflow-engine §6, §테스트 기준 FIN-I01 입력 경계).
 */
class RestTwinSnapshotClientNormalizationTest {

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
		return body;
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

	private static DailyLedgerInput normalize(Map<String, Object> body) {
		return RestTwinSnapshotClient.toDailyLedgerInput(body, STORE_ID, TWIN_VERSION, Money.of(500_000L), BASE);
	}

	@Nested
	@DisplayName("정산 이중 계산 방지 (BR-002, BR-003)")
	class Reconciliation {

		@Test
		@DisplayName("reconciliationStatus 가 MATCHED 인 expectedFlow 는 원장에 없다")
		void matchedIsExcluded() {
			Map<String, Object> body = baseBody();
			body.put("expectedFlows", List.of(
					expectedFlow("flow_a", "IN", 300_000L, "2026-09-05T09:00:00+09:00", "MATCHED"),
					expectedFlow("flow_b", "IN", 200_000L, "2026-09-06T09:00:00+09:00", "UNMATCHED")));

			DailyLedgerInput input = normalize(body);

			assertThat(input.entries()).hasSize(1);
			assertThat(input.entries().get(0).eventId()).isEqualTo("flow_b");
		}
	}

	@Nested
	@DisplayName("반복 흐름 효력 구간 (effectiveFrom~effectiveTo)")
	class EffectivePeriod {

		@Test
		@DisplayName("effectiveTo 가 지난 반복 흐름은 그 이후 날짜에 찍히지 않는다")
		void expiredFlowNotProjectedAfterEffectiveTo() {
			// dayOfMonth=10 이 30일 창 안에 발생하는 유일한 날은 09-10 이다. effectiveTo 를
			// 그 하루 전(09-09)으로 두면 "그 이후엔 안 찍힌다"를 결과가 비는 것으로 증명할 수
			// 있다 — effectiveTo=09-10 처럼 발생일과 같은 날로 두면(이전 버전) 애초에 그 하나뿐인
			// 발생이 배제되는지 반영되는지 구분이 안 된다.
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(recurringFlow(
					"flow_rent", "OUT", 500_000L, 10, "2026-01-01", "2026-09-09", "LAST_CALENDAR_DAY")));

			DailyLedgerInput input = normalize(body);

			assertThat(input.entries()).isEmpty();
		}

		@Test
		@DisplayName("effectiveFrom 이전 날짜에는 찍히지 않는다")
		void notProjectedBeforeEffectiveFrom() {
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(recurringFlow(
					"flow_new", "OUT", 100_000L, 5, "2026-09-20", null, "LAST_CALENDAR_DAY")));

			DailyLedgerInput input = normalize(body);

			// dayOfMonth=5 인데 9월 5일은 effectiveFrom(09-20) 이전이라 제외되고, 10월 5일도
			// horizonEnd(09-30) 밖이라 제외된다 — 이 창에는 발생일이 아예 없다.
			assertThat(input.entries()).isEmpty();
		}

		@Test
		@DisplayName("dayOfMonth 가 31 이면 30일 달에서 말일로 간다")
		void day31ClampsToLastDayOfShortMonth() {
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(recurringFlow(
					"flow_31", "OUT", 100_000L, 31, "2026-01-01", null, "LAST_CALENDAR_DAY")));

			DailyLedgerInput input = normalize(body);

			assertThat(input.entries()).extracting(CashflowEntry::date)
					.containsExactly(LocalDate.of(2026, 9, 30));
		}
	}

	@Nested
	@DisplayName("eventId — flowId 근간, 중복 없이 유일")
	class EventIdRule {

		@Test
		@DisplayName("expectedFlow 는 flowId 를 그대로 eventId 로 쓴다")
		void expectedFlowKeepsFlowIdVerbatim() {
			Map<String, Object> body = baseBody();
			body.put("expectedFlows", List.of(
					expectedFlow("flow_settlement_1", "IN", 100_000L, "2026-09-05T09:00:00+09:00", "UNMATCHED")));

			DailyLedgerInput input = normalize(body);

			assertThat(input.entries().get(0).eventId()).isEqualTo("flow_settlement_1");
		}

		@Test
		@DisplayName("recurringFlow 는 flowId 에 발생일을 붙여 30일 창 안에서 유일하다")
		void recurringFlowEventIdIsUniquePerOccurrence() {
			// dayOfMonth=31, baseDate=2026-01-31 이면 30일 창(~03-01) 안에 같은 flowId 가
			// 두 번 나온다 — 1월은 31일 그대로, 2월은 28일(2026 은 평년)로 clamp. flowId 를
			// 그대로 썼다면 이 테스트가 eventId 중복 거부에 걸려 실패했을 것이다.
			Map<String, Object> body = baseBody();
			body.put("asOf", "2026-01-31T09:00:00+09:00");
			body.put("recurringFlows", List.of(recurringFlow(
					"flow_rent", "OUT", 500_000L, 31, "2026-01-01", null, "LAST_CALENDAR_DAY")));

			DailyLedgerInput input = RestTwinSnapshotClient.toDailyLedgerInput(
					body, STORE_ID, TWIN_VERSION, Money.of(500_000L), LocalDate.of(2026, 1, 31));

			assertThat(input.entries()).extracting(CashflowEntry::date)
					.containsExactly(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28));
			assertThat(input.entries()).extracting(CashflowEntry::eventId)
					.containsExactly("flow_rent:2026-01-31", "flow_rent:2026-02-28");
		}
	}

	@Nested
	@DisplayName("펼침 상한")
	class HorizonCap {

		@Test
		@DisplayName("펼침 상한이 baseDate + 29일이다 — 그 뒤 발생일은 만들지 않는다")
		void doesNotProjectBeyondTwentyNineDays() {
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(recurringFlow(
					"flow_rent", "OUT", 500_000L, 25, "2026-01-01", null, "LAST_CALENDAR_DAY")));

			DailyLedgerInput input = normalize(body);

			// 09-25 는 창 안, 10-25 는 baseDate+29(09-30) 밖이라 없어야 한다.
			assertThat(input.entries()).extracting(CashflowEntry::date)
					.containsExactly(LocalDate.of(2026, 9, 25));
		}
	}

	@Nested
	@DisplayName("거부 경로 — 재시도해도 같은 결과 (IllegalArgumentException)")
	class Rejections {

		@Test
		@DisplayName("confidenceLevel 이 없으면 거부한다")
		void missingConfidenceLevelRejected() {
			Map<String, Object> body = baseBody();
			body.remove("confidenceLevel");

			assertThatThrownBy(() -> normalize(body)).isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		@DisplayName("confidenceLevel 이 알 수 없는 값이면 LOW 로 추정하지 않고 거부한다")
		void unknownConfidenceLevelRejected() {
			Map<String, Object> body = baseBody();
			body.put("confidenceLevel", "GARBAGE");

			assertThatThrownBy(() -> normalize(body)).isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		@DisplayName("limitations 가 없으면 거부한다")
		void missingLimitationsRejected() {
			Map<String, Object> body = baseBody();
			body.remove("limitations");

			assertThatThrownBy(() -> normalize(body)).isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		@DisplayName("currentCashBalance 가 없으면 거부한다 (재시도로 해결되지 않는 계약 위반)")
		void missingCurrentCashBalanceRejected() {
			Map<String, Object> body = baseBody();
			body.remove("currentCashBalance");

			assertThatThrownBy(() -> normalize(body)).isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		@DisplayName("invalidDayPolicy 가 null 이면 거부한다 (LAST_CALENDAR_DAY 로 추정하지 않는다)")
		void nullInvalidDayPolicyRejected() {
			Map<String, Object> body = baseBody();
			Map<String, Object> flow = recurringFlow("flow_rent", "OUT", 500_000L, 25, "2026-01-01", null, null);
			body.put("recurringFlows", List.of(flow));

			assertThatThrownBy(() -> normalize(body)).isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		@DisplayName("invalidDayPolicy 가 지원하지 않는 값이면 거부한다")
		void unsupportedInvalidDayPolicyRejected() {
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(recurringFlow(
					"flow_rent", "OUT", 500_000L, 25, "2026-01-01", null, "FIRST_CALENDAR_DAY")));

			assertThatThrownBy(() -> normalize(body)).isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		@DisplayName("effectiveFrom 이 없으면 NPE 대신 도메인 오류로 거부한다")
		void missingEffectiveFromRejectedNotNpe() {
			Map<String, Object> body = baseBody();
			Map<String, Object> flow = recurringFlow(
					"flow_rent", "OUT", 500_000L, 25, "2026-01-01", null, "LAST_CALENDAR_DAY");
			flow.remove("effectiveFrom");
			body.put("recurringFlows", List.of(flow));

			assertThatThrownBy(() -> normalize(body)).isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		@DisplayName("asOf 형식이 틀리면 DateTimeParseException 대신 IllegalArgumentException 이다")
		void malformedAsOfRejectedNotDateTimeParseException() {
			Map<String, Object> body = baseBody();
			body.put("asOf", "2026-13-99");

			assertThatThrownBy(() -> normalize(body))
					.isInstanceOf(IllegalArgumentException.class)
					.hasCauseInstanceOf(java.time.format.DateTimeParseException.class);
		}

		@Test
		@DisplayName("effectiveTo 형식이 틀리면 IllegalArgumentException 으로 거부한다")
		void malformedEffectiveToRejected() {
			Map<String, Object> body = baseBody();
			body.put("recurringFlows", List.of(recurringFlow(
					"flow_rent", "OUT", 500_000L, 25, "2026-01-01", "어제", "LAST_CALENDAR_DAY")));

			assertThatThrownBy(() -> normalize(body))
					.isInstanceOf(IllegalArgumentException.class)
					.hasCauseInstanceOf(java.time.format.DateTimeParseException.class);
		}

		@Test
		@DisplayName("limitations 가 배열이 아니면 ClassCastException 대신 IllegalArgumentException 이다")
		void limitationsWrongTypeRejectedNotClassCastException() {
			Map<String, Object> body = baseBody();
			body.put("limitations", "없음");

			assertThatThrownBy(() -> normalize(body))
					.isInstanceOf(IllegalArgumentException.class)
					.hasCauseInstanceOf(ClassCastException.class);
		}
	}
}
