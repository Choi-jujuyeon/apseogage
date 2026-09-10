package com.ssafy.apseogage.simulation.ai.chat.application;

import com.ssafy.apseogage.simulation.ai.chat.domain.AnswerSource;
import com.ssafy.apseogage.simulation.ai.summary.domain.SummaryMetric;
import com.ssafy.apseogage.simulation.ai.summary.domain.SummaryTimepoint;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ToolCode;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ToolResult;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Tool 결과를 <b>확정 수치</b>로 옮긴다 (Spec 설계 4).
 *
 * <p><b>이 클래스가 제1원칙의 실행 형태다.</b> 숫자 판정은 Backend 다 — AI Service 에는
 * 이미 확정된 값만 넘어간다. 그리고 교차검증이 성립하는 전제이기도 하다: LLM 이 본
 * 숫자와 나중에 대조하는 숫자가 <b>같은 출처</b>여야 한다.
 *
 * <p><b>모르는 키는 버린다.</b> Tool 이 payload 필드를 늘렸을 때 그것이 검증 없이
 * 프롬프트로 흘러가면 안 된다. 지표를 늘리려면 여기에 매핑을 추가해야 하고, 그건
 * 리뷰를 거친다.
 */
@Component
public class ChatMetricAssembler {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	/** 조립 결과. */
	public record Assembled(
			List<SummaryMetric> metrics,
			List<SummaryTimepoint> timepoints,
			List<AnswerSource> sources) {

		public boolean isEmpty() {
			return metrics.isEmpty();
		}
	}

	/**
	 * 성공한 Tool 결과만 모아 확정 수치를 만든다.
	 *
	 * <p>실패·비가용 결과는 건너뛴다 — 그 사유는 {@code warnings} 로 따로 전달된다.
	 */
	public Assembled assemble(List<ToolResult> results) {
		List<SummaryMetric> metrics = new ArrayList<>();
		List<SummaryTimepoint> timepoints = new ArrayList<>();
		List<AnswerSource> sources = new ArrayList<>();

		int sourceSeq = 0;

		for (ToolResult result : results) {
			if (!result.usable() || result.payload().isEmpty()) {
				continue;
			}

			sourceSeq++;
			String sourceId = "src_" + sourceSeq;

			if (result.toolCode() == ToolCode.STORE_FINANCIAL_READ) {
				metrics.addAll(storeMetrics(result.payload()));
				sources.add(AnswerSource.store(sourceId, result.basis().twinVersion()));
			} else if (result.toolCode() == ToolCode.SIMULATION_RESULT_READ) {
				metrics.addAll(planMetrics(result.payload()));
				timepoints.addAll(planTimepoints(result.payload()));
				sources.add(AnswerSource.plan(sourceId, "계획 계산 결과",
						text(result.payload().get("resultId")), result.basis().scenarioVersion()));
			} else if (result.toolCode() == ToolCode.SCENARIO_READ) {
				// 계획 자체에는 인용할 숫자가 없다. 출처로만 남긴다 —
				// 답변이 "겨울 확장 계획 기준" 이라고 말할 수 있게 한다.
				//
				// 키 이름은 ScenarioReadTool 이 담는 것과 같아야 한다 ("name"·"scenarioId").
				// 한동안 "scenarioName"·"scenarioPublicId" 로 읽어 둘 다 조용히 null 이었고,
				// 라벨이 기본값으로, referenceId 가 null 로 나가 "원본 보기" 가 죽어 있었다.
				sources.add(AnswerSource.scenario(sourceId,
						text(result.payload().get("name")),
						text(result.payload().get("scenarioId")),
						result.basis().scenarioVersion()));
			} else {
				// COMMERCIAL_AREA_READ 는 Adapter 가 없다. 붙으면 여기에 매핑을 추가한다.
				sourceSeq--;
			}
		}

		return new Assembled(List.copyOf(metrics), List.copyOf(timepoints), List.copyOf(sources));
	}

	/**
	 * {@code FIN-I02} payload → 확정 수치.
	 *
	 * <p>월별 항목은 <b>달마다 코드를 다르게</b> 만든다. 같은 코드가 여러 값을 가지면
	 * 교차검증이 어느 달의 값과 대조해야 하는지 알 수 없고, 프런트도 표시할 수 없다.
	 */
	private static List<SummaryMetric> storeMetrics(Map<String, Object> payload) {
		List<SummaryMetric> out = new ArrayList<>();

		LocalDate from = date(payload.get("from"));
		LocalDate to = date(payload.get("to"));
		if (from == null || to == null) {
			return List.of();
		}

		Long balance = number(payload.get("currentCashBalance"));
		if (balance != null) {
			// 잔액은 기간 지표가 아니라 시점 지표다. 기간을 종료일로 좁힌다.
			out.add(SummaryMetric.money("CURRENT_CASH_BALANCE", "현재 현금 잔액", balance, to, to));
		}

		Long unclassified = number(payload.get("unclassifiedTransactionCount"));
		if (unclassified != null && unclassified > 0) {
			// 0건은 지표로 넣지 않는다. "미분류 0건" 을 문장에 쓸 이유가 없고,
			// 넣으면 AI 가 굳이 언급해 답변이 산만해진다.
			out.add(SummaryMetric.count("UNCLASSIFIED_COUNT", "미분류 거래", unclassified, from, to));
		}
		Long unmatched = number(payload.get("unmatchedSettlementCount"));
		if (unmatched != null && unmatched > 0) {
			out.add(SummaryMetric.count("UNMATCHED_COUNT", "미대사 정산", unmatched, from, to));
		}

		for (Map<String, Object> month : rows(payload.get("monthly"))) {
			out.addAll(monthlyMetrics(month));
		}

		return out;
	}

	/** 한 달의 지표. 코드에 {@code YYYY_MM} 을 붙여 달을 구분한다. */
	private static List<SummaryMetric> monthlyMetrics(Map<String, Object> month) {
		String label = text(month.get("month"));
		if (label == null) {
			return List.of();
		}

		YearMonth ym;
		try {
			ym = YearMonth.parse(label);
		} catch (DateTimeParseException e) {
			return List.of();
		}

		LocalDate from = ym.atDay(1);
		LocalDate to = ym.atEndOfMonth();
		String suffix = "_" + label.replace('-', '_');

		List<SummaryMetric> out = new ArrayList<>();

		money(out, month, "sales", "SALES" + suffix, label + " 매출", from, to);
		money(out, month, "materialCost", "MATERIAL_COST" + suffix, label + " 재료비", from, to);
		money(out, month, "laborCost", "LABOR_COST" + suffix, label + " 인건비", from, to);
		money(out, month, "rent", "RENT" + suffix, label + " 임대료", from, to);
		money(out, month, "cashIn", "CASH_IN" + suffix, label + " 현금 유입", from, to);
		money(out, month, "cashOut", "CASH_OUT" + suffix, label + " 현금 유출", from, to);
		money(out, month, "netCashFlow", "NET_CASH_FLOW" + suffix, label + " 순현금흐름", from, to);

		Object ratio = month.get("materialCostRatio");
		if (ratio instanceof Number value) {
			// null 이면 매출이 0인 달이다. 0.0 으로 바꾸지 않는다 (FIN-I02).
			out.add(SummaryMetric.percent("MATERIAL_COST_RATIO" + suffix,
					label + " 재료비 비중", value.doubleValue(), from, to));
		}

		return out;
	}

	private static void money(List<SummaryMetric> out, Map<String, Object> row, String key,
			String code, String label, LocalDate from, LocalDate to) {

		Long value = number(row.get(key));
		if (value != null) {
			out.add(SummaryMetric.money(code, label, value, from, to));
		}
	}

	/** {@code SIMULATION_RESULT_READ} payload → 확정 수치. */
	private static List<SummaryMetric> planMetrics(Map<String, Object> payload) {
		List<SummaryMetric> out = new ArrayList<>();

		// 계산 결과의 기간은 payload 에 없다. 월별 타임라인의 양 끝을 쓴다.
		List<Map<String, Object>> timeline = rows(payload.get("monthlyTimeline"));
		LocalDate from = timeline.isEmpty() ? null : date(timeline.get(0).get("periodStart"));
		LocalDate to = timeline.isEmpty()
				? null : date(timeline.get(timeline.size() - 1).get("periodEnd"));
		if (from == null || to == null) {
			return List.of();
		}

		Map<String, String> labels = new LinkedHashMap<>();
		labels.put("minimumBalance", "최저 잔액");
		labels.put("maximumShortfall", "최대 부족액");
		labels.put("safetyMargin", "안전마진");
		labels.put("endingBalance", "기말 잔액");

		for (Map.Entry<String, String> entry : labels.entrySet()) {
			Long value = number(payload.get(entry.getKey()));
			if (value != null) {
				out.add(SummaryMetric.money(
						screamingSnake(entry.getKey()), entry.getValue(), value, from, to));
			}
		}

		return out;
	}

	/**
	 * 계산 결과의 확정 <b>시점</b>.
	 *
	 * <p>{@code null} 인 시점도 담는다. "자금 부족이 발생하지 않는다"와 "그 시점을
	 * 조회하지 않았다"는 다르다 — 담아 두면 AI 가 날짜를 말했을 때 근거 없음이 잡힌다
	 * ({@code FR-SIM-009}).
	 */
	private static List<SummaryTimepoint> planTimepoints(Map<String, Object> payload) {
		Map<String, String> labels = new LinkedHashMap<>();
		labels.put("firstCashGapAt", "첫 자금 부족 시점");
		labels.put("firstReserveBreachAt", "첫 최소 유지 잔액 위반 시점");
		labels.put("cashGapRecoveryAt", "자금 부족 회복 시점");
		labels.put("reserveRecoveryAt", "최소 유지 잔액 회복 시점");

		List<SummaryTimepoint> out = new ArrayList<>();
		for (Map.Entry<String, String> entry : labels.entrySet()) {
			if (!payload.containsKey(entry.getKey())) {
				continue;
			}
			out.add(new SummaryTimepoint(
					screamingSnake(entry.getKey()), entry.getValue(), date(payload.get(entry.getKey()))));
		}
		return out;
	}

	/** {@code firstCashGapAt} → {@code FIRST_CASH_GAP_AT}. */
	private static String screamingSnake(String camel) {
		StringBuilder out = new StringBuilder(camel.length() + 8);
		for (int i = 0; i < camel.length(); i++) {
			char c = camel.charAt(i);
			if (Character.isUpperCase(c) && i > 0) {
				out.append('_');
			}
			out.append(Character.toUpperCase(c));
		}
		return out.toString();
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> rows(Object value) {
		if (value instanceof List<?> list) {
			List<Map<String, Object>> out = new ArrayList<>();
			for (Object item : list) {
				if (item instanceof Map<?, ?> map) {
					out.add((Map<String, Object>) map);
				}
			}
			return out;
		}
		return List.of();
	}

	private static Long number(Object value) {
		return value instanceof Number n ? n.longValue() : null;
	}

	private static String text(Object value) {
		return value == null ? null : String.valueOf(value);
	}

	/**
	 * payload 의 날짜를 읽는다.
	 *
	 * <p>Tool 마다 타입이 다르다 — SQL 조회는 {@link OffsetDateTime}, Internal REST 는
	 * ISO 문자열이다. 시각은 <b>KST 로 해석</b>한다. UTC 로 읽으면 09:00 이전 시점이
	 * 하루 앞으로 밀려, AI 가 맞게 말한 날짜가 폐기된다.
	 */
	private static LocalDate date(Object value) {
		if (value instanceof LocalDate d) {
			return d;
		}
		if (value instanceof OffsetDateTime odt) {
			return odt.atZoneSameInstant(KST).toLocalDate();
		}
		if (value instanceof CharSequence cs) {
			String raw = cs.toString().trim();
			if (raw.isEmpty()) {
				return null;
			}
			try {
				return LocalDate.parse(raw);
			} catch (DateTimeParseException ignored) {
				try {
					return OffsetDateTime.parse(raw).atZoneSameInstant(KST).toLocalDate();
				} catch (DateTimeParseException e) {
					return null;
				}
			}
		}
		return null;
	}
}
