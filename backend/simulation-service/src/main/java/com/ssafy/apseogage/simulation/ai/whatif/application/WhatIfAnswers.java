package com.ssafy.apseogage.simulation.ai.whatif.application;

import com.ssafy.apseogage.simulation.ai.chat.application.AnswerPlanner;
import com.ssafy.apseogage.simulation.ai.chat.domain.AnswerSource;
import com.ssafy.apseogage.simulation.ai.chat.domain.ChatAnswer;
import com.ssafy.apseogage.simulation.ai.chat.domain.ChatQuestion;
import com.ssafy.apseogage.simulation.ai.summary.application.FigureExtractor;
import com.ssafy.apseogage.simulation.ai.summary.domain.SummaryMetric;
import com.ssafy.apseogage.simulation.ai.summary.domain.SummaryTimepoint;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.SourceType;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ToolBasis;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ToolCallRequest;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ToolCode;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ToolResult;
import com.ssafy.apseogage.simulation.ai.whatif.domain.AnswerAction;
import com.ssafy.apseogage.simulation.ai.whatif.domain.BalanceChart;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 챗봇 답변 파이프라인에 "말로 하는 시뮬레이션"을 끼우는 자리 (Spec 2026-09-26-ai-chat-demo-upgrade §E).
 *
 * <p>{@code ChatAnswerService} 는 이 클래스를 네 번 부른다 — 계획을 거른 뒤({@link #screen}), 조회 뒤
 * 되물을지({@link #clarification}), 수치 조립({@link #assemble}), 마지막에 그래프·버튼({@link #attach}).
 * 가정 계산의 규칙을 여기 모아 두어 공용 파이프라인은 호출 한 줄씩만 갖는다.
 *
 * <p><b>숫자는 전부 Engine 결과다.</b> 지표·시점·그래프는 {@code WhatIfSimulateTool} payload 에서만
 * 만든다. LLM 은 이 지표로 문장만 쓰고, 문장은 {@code SummaryVerifier} 가 대조한다.
 */
public final class WhatIfAnswers {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	static final String NOT_SAVED =
			"챗봇의 가정 계산은 저장되지 않습니다. 계획으로 남기려면 시뮬레이션에서 직접 추가해 저장해 주세요.";
	static final String MONTH_END_ONLY =
			"월말 잔액 기준으로 계산했습니다. 달 중간의 일시적인 부족은 보이지 않을 수 있습니다.";
	static final String RESERVE_UNKNOWN =
			"최소 유지 잔액 정보를 찾지 못해 최소 유지 잔액과는 비교하지 않았습니다.";

	private final WhatIfDraftGuard guard;

	public WhatIfAnswers(FigureExtractor figures) {
		this.guard = new WhatIfDraftGuard(figures);
	}

	// ── 1. 계획 거르기 ─────────────────────────────────────────

	/** 가정 계산 호출의 파라미터에서 사장님이 말하지 않은 금액·시작 월·기간을 지운다. */
	public AnswerPlanner.Plan screen(AnswerPlanner.Plan plan, ChatQuestion question) {
		return screen(plan, question, YearMonth.now(KST));
	}

	AnswerPlanner.Plan screen(AnswerPlanner.Plan plan, ChatQuestion question, YearMonth today) {
		if (plan.toolCalls().stream().noneMatch(c -> isWhatIf(c.toolCode()))) {
			return plan;
		}
		List<String> utterances = new ArrayList<>();
		utterances.add(question.content());
		question.history().stream()
				.filter(turn -> turn.role() == ChatQuestion.Role.USER)
				.map(ChatQuestion.Turn::content)
				.forEach(utterances::add);

		List<ToolCallRequest> calls = plan.toolCalls().stream()
				.map(call -> !isWhatIf(call.toolCode()) ? call
						: new ToolCallRequest(call.toolCode(),
								guard.screen(call.parameters(), utterances, today), call.expectedBasis()))
				.toList();
		return new AnswerPlanner.Plan(calls, plan.answerableWithoutTools(), plan.intent());
	}

	// ── 2. 되묻기 ──────────────────────────────────────────────

	/**
	 * 계산하지 못한 가정 계산이면 <b>서버가 만든</b> 되묻기 답변. 계산했거나 가정 질문이 아니면 비어 있다.
	 *
	 * <p>문장은 LLM 이 쓰지 않는다 — 무엇이 빠졌는지는 서버가 안다. 숫자 없이 사장님이 말한 계획 이름과
	 * 빠진 항목만 말한다. 금액을 짐작해 채우지 않는다 (FR-AI-002).
	 */
	public Optional<ChatAnswer> clarification(List<ToolResult> results, ToolBasis basis) {
		ToolResult found = result(results);
		Map<String, Object> payload = found == null ? null : found.payload();
		if (payload == null || "COMPUTED".equals(payload.get("status"))) {
			return Optional.empty();
		}
		String text = switch (String.valueOf(payload.get("status"))) {
			case "NEEDS_INPUT" -> found.toolCode() == ToolCode.WHAT_IF_LIMIT
					? WhatIfExploreAnswers.LIMIT_NEEDS_WHAT : askFor(payload);
			case "NOT_AN_EXPENSE" -> WhatIfExploreAnswers.NOT_AN_EXPENSE;
			case "UNSUPPORTED" -> "「" + payload.get("title") + "」처럼 비율로 계산하는 계획은 챗봇에서 아직 계산하지 못해요. "
					+ "시뮬레이션에서 직접 넣어 보세요.";
			case "OUT_OF_RANGE" -> "지금 계산할 수 있는 기간은 " + korean(payload.get("baseMonth")) + "부터 "
					+ korean(payload.get("lastMonth")) + "까지예요. 그 안의 달로 다시 알려 주세요.";
			case "TWIN_NOT_READY" -> "가게 분석이 아직 끝나지 않아 계산할 수 없어요. 분석을 먼저 완료해 주세요.";
			default -> "이 계획은 지금 챗봇에서 계산하지 못했어요. 시뮬레이션에서 직접 넣어 보세요.";
		};
		ChatAnswer answer = ChatAnswer.conversational(text, basis, List.of());
		return Optional.of("TWIN_NOT_READY".equals(payload.get("status")) ? answer
				: answer.withWhatIf(null, List.of(action(payload))));
	}

	private static String askFor(Map<String, Object> payload) {
		@SuppressWarnings("unchecked")
		List<String> missing = (List<String>) payload.getOrDefault("missing", List.of());
		if (missing.contains("WHAT")) {
			return "어떤 계획인지 조금 더 알려 주세요. '알바 한 명 더 뽑으면?', '커피머신을 사면?'처럼 물어봐 주세요.";
		}
		boolean recurring = Boolean.TRUE.equals(payload.get("recurring"));
		List<String> needs = new ArrayList<>();
		if (missing.contains("AMOUNT")) needs.add(recurring ? "한 달에 드는 금액" : "드는 금액");
		if (missing.contains("START_MONTH")) needs.add("시작하는 달");
		String example = missing.contains("AMOUNT") && missing.contains("START_MONTH")
				? (recurring ? "다음 달부터 월 ○○만원이면?" : "다음 달에 ○○만원이면?")
				: missing.contains("AMOUNT") ? (recurring ? "월 ○○만원이면?" : "○○만원이면?") : "다음 달부터라면?";
		return "「" + payload.get("title") + "」 계획을 계산하려면 " + String.join("과 ", needs)
				+ "을 알려 주세요. 금액은 짐작해서 넣지 않아요. 예: '" + example + "'";
	}

	// ── 3. 수치 조립 ───────────────────────────────────────────

	/**
	 * 조립 결과.
	 *
	 * @param limitations Backend 가 판정한 사실. AI 문구와 섞지 않는다
	 */
	public record Assembly(List<SummaryMetric> metrics, List<SummaryTimepoint> timepoints,
			AnswerSource source, List<String> limitations) {
	}

	/** 가정 계산 계열 Tool 인가 — 단건·최적 시작 달·한도 찾기 (Spec 2026-09-26-chat-explore-tools). */
	public static boolean isWhatIf(ToolCode tool) {
		return tool == ToolCode.WHAT_IF_SIMULATE || tool == ToolCode.WHAT_IF_BEST_START || tool == ToolCode.WHAT_IF_LIMIT;
	}

	/** 도구 종류에 맞게 조립한다. 계산하지 않았으면 {@code null}. */
	public static Assembly assemble(ToolCode tool, Map<String, Object> payload, String sourceId) {
		return tool == ToolCode.WHAT_IF_SIMULATE ? assemble(payload, sourceId)
				: WhatIfExploreAnswers.assemble(tool, payload, sourceId);
	}

	/** 계산된 payload → 확정 수치·시점. 계산하지 않았으면 {@code null}. */
	public static Assembly assemble(Map<String, Object> payload, String sourceId) {
		if (!"COMPUTED".equals(payload.get("status"))) {
			return null;
		}
		YearMonth base = YearMonth.parse(String.valueOf(payload.get("baseMonth")));
		YearMonth last = YearMonth.parse(String.valueOf(payload.get("lastMonth")));
		LocalDate from = base.atDay(1);
		LocalDate to = last.atEndOfMonth();
		Map<?, ?> plan = (Map<?, ?>) payload.get("planRisk");
		Map<?, ?> baseline = (Map<?, ?>) payload.get("baselineRisk");
		Long reserve = number(payload.get("reserve"));
		boolean recurring = Boolean.TRUE.equals(payload.get("recurring"));

		Tightest tightest = tightest(payload, plan);
		String tightMonth = korean(tightest.month());
		LocalDate tightFrom = tightest.month().atDay(1);
		LocalDate tightTo = tightest.month().atEndOfMonth();

		List<SummaryMetric> metrics = new ArrayList<>();
		metrics.add(SummaryMetric.money("WHAT_IF_AMOUNT", recurring ? "이 계획의 한 달 금액" : "이 계획의 금액",
				number(payload.get("amount")), from, to));
		long planMin = tightest.plan();
		metrics.add(SummaryMetric.money("WHAT_IF_PLAN_MIN_BALANCE",
				"이 계획을 시작한 뒤 가장 빠듯한 달(" + tightMonth + ") 월말 잔액", planMin, tightFrom, tightTo));
		if (tightest.baseline() != null) {
			// 같은 달의 "지금 그대로" 와 차이. 차이는 부호 없이 싣고 방향을 이름에 담는다 — ENDING_GAP 과 같다.
			metrics.add(SummaryMetric.money("WHAT_IF_BASELINE_SAME_MONTH_BALANCE",
					"지금 그대로면 같은 달(" + tightMonth + ") 월말 잔액", tightest.baseline(), tightFrom, tightTo));
			long diff = planMin - tightest.baseline();
			if (diff != 0) {
				metrics.add(SummaryMetric.money("WHAT_IF_TIGHTEST_MONTH_GAP",
						"가장 빠듯한 달(" + tightMonth + ")에 지금 그대로보다 " + (diff < 0 ? "적은 돈" : "많은 돈"),
						Math.abs(diff), tightFrom, tightTo));
			}
		}
		metrics.add(SummaryMetric.money("WHAT_IF_BASELINE_MIN_BALANCE", "지금 그대로면 가장 낮은 월말 잔액",
				number(baseline.get("minimumBalance")), from, to));
		long planEnd = number(plan.get("endingBalance"));
		long baseEnd = number(baseline.get("endingBalance"));
		metrics.add(SummaryMetric.money("WHAT_IF_PLAN_ENDING_BALANCE", "이 계획대로면 1년 뒤(마지막 달) 월말 잔액", planEnd, from, to));
		metrics.add(SummaryMetric.money("WHAT_IF_BASELINE_ENDING_BALANCE", "지금 그대로면 1년 뒤(마지막 달) 월말 잔액",
				baseEnd, from, to));
		// 차이는 부호 없이 싣고 방향을 이름에 담는다. "900만원 적게 남아요" 의 900만원이 그대로 대조되게 한다.
		long gap = planEnd - baseEnd;
		metrics.add(SummaryMetric.money("WHAT_IF_ENDING_GAP",
				gap < 0 ? "1년 뒤 지금 그대로보다 적게 남는 돈" : "1년 뒤 지금 그대로보다 더 남는 돈",
				Math.abs(gap), from, to));
		if (reserve != null) {
			metrics.add(SummaryMetric.money("WHAT_IF_RESERVE", "최소 유지 잔액", reserve, from, to));
			long margin = planMin - reserve;
			metrics.add(SummaryMetric.money("WHAT_IF_RESERVE_MARGIN",
					margin >= 0 ? "가장 빠듯한 달에도 최소 유지 잔액보다 여유 있는 돈"
							: "가장 빠듯한 달에 최소 유지 잔액보다 모자라는 돈",
					Math.abs(margin), from, to));
		}

		List<SummaryTimepoint> timepoints = new ArrayList<>();
		timepoints.add(new SummaryTimepoint("WHAT_IF_START_MONTH", "계획 시작 달",
				monthStart(payload.get("startMonth"))));
		timepoints.add(new SummaryTimepoint("WHAT_IF_PLAN_MIN_MONTH", "이 계획을 시작한 뒤 가장 빠듯한 달", tightFrom));
		timepoints.add(new SummaryTimepoint("WHAT_IF_BASELINE_MIN_MONTH", "지금 그대로면 가장 빠듯한 달",
				monthStart(baseline.get("minimumMonth"))));
		timepoints.add(new SummaryTimepoint("WHAT_IF_PLAN_FIRST_CASH_GAP", "이 계획대로면 처음 잔액이 마이너스가 되는 달",
				monthStart(plan.get("firstCashGapMonth"))));
		if (reserve != null) {
			timepoints.add(new SummaryTimepoint("WHAT_IF_PLAN_FIRST_RESERVE_BREACH",
					"이 계획대로면 처음 최소 유지 잔액보다 낮아지는 달", monthStart(plan.get("firstReserveBreachMonth"))));
		}

		List<String> limitations = new ArrayList<>(List.of(NOT_SAVED, MONTH_END_ONLY));
		if (Boolean.TRUE.equals(payload.get("durationAssumed"))) {
			limitations.add("기간을 말씀하지 않아 " + korean(payload.get("startMonth")) + "부터 계산 기간 끝("
					+ korean(payload.get("lastMonth")) + ")까지 계속된다고 보고 계산했습니다.");
		}
		if (reserve == null) {
			limitations.add(RESERVE_UNKNOWN);
		}

		AnswerSource source = new AnswerSource(sourceId, SourceType.STORE,
				"지금 가게 흐름에 이 계획을 더한 가정 계산 (저장 안 함)", "FINANCIAL_TWIN", null,
				number(payload.get("twinVersion")), null);
		return new Assembly(List.copyOf(metrics), List.copyOf(timepoints), source, List.copyOf(limitations));
	}

	/** 계획 시작 뒤 가장 빠듯한 달과 그 달의 두 월말 잔액. {@code baseline} 은 모르면 {@code null}. */
	record Tightest(YearMonth month, long plan, Long baseline) {
	}

	/**
	 * 계획 시작 달부터 계산 끝까지에서 이 계획의 월말 잔액이 가장 낮은 달 (Spec 2026-09-26-ai-answer-polish 4).
	 *
	 * <p>Engine 의 12개월 최저는 계획 시작 전 달일 수 있다 — 그 달은 계획과 무관하게 지금 그대로와 같다.
	 * "12월부터 알바를 뽑으면 9월이 가장 빠듯해요" 는 참이지만 답이 아니다. 계산하지 않고 Engine 이 낸
	 * 월별 값({@code months}·{@code plan}·{@code baseline}) 중에서 고른다. 같으면 이른 달이다.
	 * 월별 값이 없거나 모양이 어긋나면 Engine 의 12개월 최저를 쓴다 (예전 동작).
	 */
	static Tightest tightest(Map<String, Object> payload, Map<?, ?> planRisk) {
		if (payload.get("months") instanceof List<?> months && payload.get("plan") instanceof List<?> plan
				&& payload.get("baseline") instanceof List<?> baseline && payload.get("startMonth") != null
				&& months.size() == plan.size() && months.size() == baseline.size()) {
			YearMonth start = YearMonth.parse(String.valueOf(payload.get("startMonth")));
			Tightest best = null;
			for (int i = 0; i < months.size(); i++) {
				YearMonth month = YearMonth.parse(String.valueOf(months.get(i)));
				Long planBalance = number(plan.get(i));
				Long baseBalance = number(baseline.get(i));
				if (month.isBefore(start) || planBalance == null || baseBalance == null) {
					continue;
				}
				if (best == null || planBalance < best.plan()) {
					best = new Tightest(month, planBalance, baseBalance);
				}
			}
			if (best != null) {
				return best;
			}
		}
		return new Tightest(YearMonth.parse(String.valueOf(planRisk.get("minimumMonth"))),
				number(planRisk.get("minimumBalance")), null);
	}

	// ── 4. 그래프·버튼 ─────────────────────────────────────────

	/** 계산한 가정 계산이 있으면 그래프와 "시뮬레이션 열기" 버튼을 붙인다. */
	public ChatAnswer attach(ChatAnswer answer, List<ToolResult> results) {
		ToolResult found = result(results);
		Map<String, Object> payload = found == null ? null : found.payload();
		if (payload == null || !"COMPUTED".equals(payload.get("status"))) {
			return answer;
		}
		if (found.toolCode() != ToolCode.WHAT_IF_SIMULATE) {
			return answer.withWhatIf(WhatIfExploreAnswers.chart(found.toolCode(), payload),
					List.of(WhatIfExploreAnswers.action(found.toolCode(), payload)));
		}
		return answer.withWhatIf(chart(payload), List.of(action(payload)));
	}

	@SuppressWarnings("unchecked")
	static BalanceChart chart(Map<String, Object> payload) {
		return new BalanceChart(BalanceChart.MONTHLY_BALANCE, (List<String>) payload.get("months"),
				List.of(new BalanceChart.Series("BASELINE", "지금 그대로", (List<Long>) payload.get("baseline")),
						new BalanceChart.Series("PLAN", "이 계획", (List<Long>) payload.get("plan"))),
				number(payload.get("reserve")));
	}

	private static AnswerAction action(Map<String, Object> payload) {
		Object duration = payload.get("durationMonths");
		return AnswerAction.openSimulation(new AnswerAction.Draft(
				(String) payload.get("presetId"), (String) payload.get("title"), number(payload.get("amount")),
				(String) payload.get("startMonth"), duration instanceof Number n ? n.intValue() : null));
	}

	/** 이 답변의 가정 계산 결과 하나. 없거나 실패했으면 {@code null}. */
	private static ToolResult result(List<ToolResult> results) {
		for (ToolResult result : results) {
			if (isWhatIf(result.toolCode()) && result.usable() && !result.payload().isEmpty()) {
				return result;
			}
		}
		return null;
	}

	private static Long number(Object value) {
		return value instanceof Number n ? n.longValue() : null;
	}

	private static LocalDate monthStart(Object value) {
		return value == null ? null : YearMonth.parse(String.valueOf(value)).atDay(1);
	}

	/** {@code 2026-12} → {@code 2026년 12월}. */
	private static String korean(Object month) {
		YearMonth ym = YearMonth.parse(String.valueOf(month));
		return ym.getYear() + "년 " + ym.getMonthValue() + "월";
	}
}
