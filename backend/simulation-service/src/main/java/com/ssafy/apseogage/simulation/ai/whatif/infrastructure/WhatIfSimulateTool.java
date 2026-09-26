package com.ssafy.apseogage.simulation.ai.whatif.infrastructure;

import com.ssafy.apseogage.simulation.ai.toolgateway.domain.AiRequestContext;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ReadOnlyTool;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ToolCode;
import com.ssafy.apseogage.simulation.ai.whatif.application.WhatIfToolSpec;
import com.ssafy.apseogage.simulation.card.application.CardStorageService;
import com.ssafy.apseogage.simulation.card.application.EphemeralPlanPreview;
import com.ssafy.apseogage.simulation.card.application.EphemeralPlanPreview.Result;
import com.ssafy.apseogage.simulation.card.application.EphemeralPlanPreview.Risk;
import com.ssafy.apseogage.simulation.card.application.EphemeralPlanPreview.Shape;
import com.ssafy.apseogage.simulation.common.web.RequestIdFilter;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/**
 * {@code WHAT_IF_SIMULATE} — 카드 초안 한 장을 지금 Twin 에 얹어 계산한다. <b>저장하지 않는다</b>.
 *
 * <p>{@link ReadOnlyTool} 인 이유: 상태를 바꾸지 않는다. 계산 결과는 이 응답에만 실리고 사라진다
 * (FR-AI-020). 계산은 {@link EphemeralPlanPreview} 가 미리보기와 같은 Engine 경로로 한다.
 *
 * <p><b>빠진 값이 있으면 계산하지 않는다.</b> 금액·시작 월을 모르면 {@code NEEDS_INPUT} 과 빠진
 * 항목만 돌려준다 — 추정 금액으로 계산하지 않는다 (FR-AI-002). 파라미터는 이미
 * {@code WhatIfDraftGuard} 가 사장님 말과 대조해 걸렀다.
 *
 * <p>payload 는 LLM 에게 그대로 가지 않는다. {@code WhatIfAnswers} 가 지표·시점·그래프로 옮긴다.
 */
@Component
public class WhatIfSimulateTool implements ReadOnlyTool {

	public static final String STATUS = "status";

	private final EphemeralPlanPreview preview;

	public WhatIfSimulateTool(EphemeralPlanPreview preview) {
		this.preview = preview;
	}

	@Override
	public ToolCode code() {
		return ToolCode.WHAT_IF_SIMULATE;
	}

	@Override
	public Map<String, Object> read(AiRequestContext context, Map<String, String> params) {
		Map<String, Object> out = new LinkedHashMap<>();

		String presetId = text(params.get(WhatIfToolSpec.PRESET_ID));
		Optional<EphemeralPlanPreview.PresetShape> preset =
				presetId == null ? Optional.empty() : preview.preset(presetId);
		String title = preset.map(EphemeralPlanPreview.PresetShape::title).orElse(title(params));
		Shape shape = preset.isPresent() ? preset.get().shape() : flow(params.get(WhatIfToolSpec.FLOW));
		Long amount = number(params.get(WhatIfToolSpec.AMOUNT));
		YearMonth start = month(params.get(WhatIfToolSpec.START_MONTH));
		Integer duration = months(params.get(WhatIfToolSpec.DURATION_MONTHS));

		out.put("presetId", preset.map(EphemeralPlanPreview.PresetShape::presetId).orElse(null));
		out.put("title", title);
		out.put("recurring", shape == null ? null : shape.recurring());
		// 나가는 돈인가 — 한도 찾기로 이어 물을 수 있는지 (Spec 2026-09-26-chat-demo-polish-2 5).
		out.put("expense", shape != null && !shape.income() && !shape.decrease());
		out.put("amount", amount);
		out.put("startMonth", start == null ? null : start.toString());
		out.put("durationMonths", duration);

		if (preset.isPresent() && shape == null) {
			// 비율·일수 카드. 원 단위 금액 하나로 계산할 수 없다 — 시뮬레이션 화면으로 안내한다.
			out.put(STATUS, "UNSUPPORTED");
			return out;
		}

		List<String> missing = new ArrayList<>();
		if (title == null || shape == null) missing.add("WHAT");
		if (amount == null) missing.add("AMOUNT");
		if (start == null) missing.add("START_MONTH");
		if (!missing.isEmpty()) {
			out.put(STATUS, "NEEDS_INPUT");
			out.put("missing", List.copyOf(missing));
			return out;
		}

		CardStorageService.Scope scope =
				new CardStorageService.Scope(context.userId(), context.businessId(), context.storeId());
		String knownPreset = out.get("presetId") == null ? null : presetId;
		Result result = preview.compute(scope, context.basis().twinVersion(), knownPreset, title, shape,
				amount, start, duration, requestId());
		// "1월부터" 처럼 연도 없이 말한 달을 플래너가 지난해로 풀면 기간 밖이 된다(2026-09-27 리허설).
		// 계산 기간보다 앞선 달이면 1년 뒤로 보고, 그 달이 기간 안이면 그 달로 계산한다.
		YearMonth nextYear = rolledIntoHorizon(start, result);
		if (nextYear != null) {
			start = nextYear;
			out.put("startMonth", start.toString());
			result = preview.compute(scope, context.basis().twinVersion(), knownPreset, title, shape,
					amount, start, duration, requestId());
		}

		out.put(STATUS, result.status().name());
		out.put("twinVersion", result.twinVersion());
		if (result.baseMonth() != null) {
			out.put("baseMonth", result.baseMonth().toString());
			out.put("lastMonth", result.baseMonth().plusMonths(11).toString());
		}
		if (result.status() != EphemeralPlanPreview.Status.COMPUTED) {
			return out;
		}
		out.put("durationMonths", result.durationMonths());
		out.put("durationAssumed", result.durationAssumed());
		out.put("months", result.months().stream().map(YearMonth::toString).toList());
		out.put("baseline", result.baseline());
		out.put("plan", result.plan());
		out.put("reserve", result.reserve());
		out.put("baselineRisk", risk(result.baselineRisk()));
		out.put("planRisk", risk(result.planRisk()));
		out.put("engineVersion", result.engineVersion());
		return out;
	}

	private static Map<String, Object> risk(Risk risk) {
		Map<String, Object> out = new LinkedHashMap<>();
		out.put("minimumBalance", risk.minimumBalance());
		out.put("minimumMonth", risk.minimumMonth().toString());
		out.put("firstCashGapMonth", risk.firstCashGapMonth() == null ? null : risk.firstCashGapMonth().toString());
		out.put("firstReserveBreachMonth",
				risk.firstReserveBreachMonth() == null ? null : risk.firstReserveBreachMonth().toString());
		out.put("reserveBreachMonthCount", risk.reserveBreachMonthCount());
		out.put("endingBalance", risk.endingBalance());
		return out;
	}

	/**
	 * 직접 적은 계획 이름. <b>숫자가 섞이면 쓰지 않는다</b> — 서버가 만든 되묻기 문장에 그대로 나가는데,
	 * AI 가 적은 숫자가 검증 없이 화면에 보이면 안 된다.
	 */
	static String title(Map<String, String> params) {
		String raw = text(params.get(WhatIfToolSpec.TITLE));
		if (raw == null || raw.matches(".*\\d.*")) {
			return raw == null ? null : "이 계획";
		}
		return raw.length() > 40 ? raw.substring(0, 40) : raw;
	}

	static Shape flow(String raw) {
		if (raw == null) return null;
		return switch (raw.trim()) {
			case "MONTHLY_EXPENSE" -> new Shape(true, false, false);
			case "ONE_TIME_EXPENSE" -> new Shape(false, false, false);
			case "MONTHLY_INCOME" -> new Shape(true, true, false);
			case "ONE_TIME_INCOME" -> new Shape(false, true, false);
			default -> null;
		};
	}

	static Long number(String raw) {
		if (raw == null || !raw.matches("\\d{1,13}")) return null;
		long value = Long.parseLong(raw);
		return value > 0 ? value : null;
	}

	/** 기간 밖이라 거절된 시작 달이 계산 기간보다 앞서고, 1년 뒤가 기간 안이면 그 달. 아니면 null. */
	static YearMonth rolledIntoHorizon(YearMonth start, Result result) {
		if (result.status() != EphemeralPlanPreview.Status.OUT_OF_RANGE || result.baseMonth() == null) {
			return null;
		}
		return rolledIntoHorizon(start, result.baseMonth());
	}

	static YearMonth rolledIntoHorizon(YearMonth start, YearMonth baseMonth) {
		if (start == null || !start.isBefore(baseMonth)) return null;
		YearMonth next = start.plusYears(1);
		return next.isBefore(baseMonth) || next.isAfter(baseMonth.plusMonths(11)) ? null : next;
	}

	static YearMonth month(String raw) {
		if (raw == null) return null;
		try {
			return YearMonth.parse(raw);
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	static Integer months(String raw) {
		if (raw == null || !raw.trim().matches("\\d{1,2}")) return null;
		int value = Integer.parseInt(raw.trim());
		return value >= 1 && value <= 12 ? value : null;
	}

	static String text(String raw) {
		return raw == null || raw.isBlank() ? null : raw.trim();
	}

	/** FIN-I01 은 {@code [A-Za-z0-9_.:-]} 만 받는다. MDC 값이 없거나 형식이 다르면 새로 만든다. */
	public static String requestId() {
		String id = MDC.get(RequestIdFilter.MDC_KEY);
		return id != null && id.matches("[A-Za-z0-9_.:-]{1,64}") ? id : UUID.randomUUID().toString();
	}
}
