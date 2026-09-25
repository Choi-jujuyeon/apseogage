package com.ssafy.apseogage.simulation.ai.whatif.application;

import com.ssafy.apseogage.simulation.card.application.EphemeralPlanPreview;
import com.ssafy.apseogage.simulation.card.application.EphemeralPlanPreview.PresetShape;
import java.util.List;
import java.util.stream.Collectors;

/**
 * {@code WHAT_IF_SIMULATE} 의 파라미터 이름과 플래너에게 보여 줄 설명 (AI-I01 {@code availableTools[]}).
 *
 * <p>파라미터는 <b>카드 초안</b>이다 — AI 가 사장님 말을 옮긴 것일 뿐 계산 입력으로 바로 쓰지 않는다.
 * 금액·시작 월은 {@link WhatIfDraftGuard} 가 질문 원문과 대조해 통과한 것만 남는다 (FR-SIM-014).
 *
 * <p>프리셋 목록은 카드 카탈로그에서 만든다. 여기 따로 적으면 카탈로그가 바뀔 때 어긋난다.
 */
public final class WhatIfToolSpec {

	public static final String PRESET_ID = "presetId";
	public static final String TITLE = "title";
	public static final String FLOW = "flow";
	public static final String AMOUNT = "amount";
	public static final String START_MONTH = "startMonth";
	public static final String DURATION_MONTHS = "durationMonths";

	public static final List<String> PARAMETERS =
			List.of(PRESET_ID, TITLE, FLOW, AMOUNT, START_MONTH, DURATION_MONTHS);

	/** 직접 적는 계획의 돈 흐름. 프리셋이면 프리셋이 정한다. */
	public static final List<String> FLOWS =
			List.of("MONTHLY_EXPENSE", "ONE_TIME_EXPENSE", "MONTHLY_INCOME", "ONE_TIME_INCOME");

	public static final String DESCRIPTION = "가정 계산(저장하지 않음): 사장님이 말한 계획 하나를 지금 가게 흐름에 더해 "
			+ "12개월 월말 잔액을 '지금 그대로'와 비교해 계산한다. '~하면?', '~해도 괜찮을까?' 같은 가정 질문에 쓴다. "
			+ "파라미터는 사장님 말을 옮긴 카드 초안이다 — "
			+ PRESET_ID + ": 아래 프리셋 중 맞는 것(없으면 비우고 " + TITLE + "·" + FLOW + "를 채운다), "
			+ TITLE + ": 계획 이름(짧게), "
			+ FLOW + ": 프리셋이 없을 때만 " + String.join("/", FLOWS)
			+ " (매달 나가는 돈/한 번 나가는 돈/매달 들어오는 돈/한 번 들어오는 돈), "
			+ AMOUNT + ": 사장님이 말한 금액을 원 단위 정수로(매달이면 한 달 금액). 말하지 않았으면 넣지 않는다, "
			+ START_MONTH + ": 시작 달 YYYY-MM. 말하지 않았으면 넣지 않는다, "
			+ DURATION_MONTHS + ": 사장님이 말한 기간(개월)일 때만. "
			+ "프리셋: " + presets();

	private WhatIfToolSpec() {
	}

	private static String presets() {
		return EphemeralPlanPreview.amountPresets().stream()
				.map(p -> p.presetId() + "(" + p.title() + "·" + flowLabel(p) + ")")
				.collect(Collectors.joining(", "));
	}

	private static String flowLabel(PresetShape preset) {
		var shape = preset.shape();
		if (shape.income()) {
			return shape.recurring() ? "매달 들어오는 돈" : "한 번 들어오는 돈";
		}
		if (shape.decrease()) {
			return "매달 줄어드는 비용";
		}
		return shape.recurring() ? "매달 나가는 돈" : "한 번 나가는 돈";
	}
}
