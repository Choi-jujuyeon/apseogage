package com.ssafy.apseogage.simulation.ai.chat.application;

import com.ssafy.apseogage.simulation.ai.chat.domain.QueryCapability;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.CapabilityCode;
import java.util.ArrayList;
import java.util.List;

/**
 * 화면에 노출할 추천 질문 ({@code AI-14} {@code suggestedQuestions}).
 *
 * <p><b>LLM 을 부르지 않는다.</b> 챗봇 진입 화면이 문장 생성에 20초를 기다릴 이유가 없고,
 * 추천 질문은 창의성이 필요한 대상이 아니다 — 지금 조회할 수 있는 것을 사용자 말로
 * 바꿔 주면 된다. AI Service 장애가 진입을 막지 않는 부수 효과도 있다.
 *
 * <p><b>{@code AVAILABLE} 인 기능만으로 만든다</b> ({@code AI-14} §5). 쓸 수 없는 기능을
 * 유도하는 질문을 보여 주면 사용자가 그것을 눌렀을 때 "답할 수 없습니다" 가 돌아온다 —
 * 화면이 스스로 실패를 유도하는 셈이다.
 */
public final class SuggestedQuestions {

	/** 계약이 상한을 정하지 않았다. 진입 화면에 4개를 넘기면 고르는 것이 일이 된다. */
	private static final int MAX = 4;

	private static final List<String> STORE = List.of(
			"지난달 대비 재료비가 얼마나 늘었어?",
			"최근 3개월 순현금흐름은 어때?");

	private static final List<String> PLAN = List.of(
			"이 계획에서 가장 위험한 달은 언제야?",
			"이 계획대로 하면 잔액이 언제 가장 낮아?");

	private static final List<String> EXTERNAL = List.of(
			"우리 동네 같은 업종은 요즘 어때?");

	private SuggestedQuestions() {
	}

	/**
	 * 가용한 기능 조합으로 질문을 만든다.
	 *
	 * <p>계획 질문을 먼저 둔다 — 계획을 지정해 들어온 사용자는 그 계획을 물으러 온 것이다.
	 */
	public static List<String> of(List<QueryCapability> capabilities) {
		List<String> out = new ArrayList<>(MAX);

		if (usable(capabilities, CapabilityCode.PLAN_RESULT_READ)) {
			out.addAll(PLAN);
		}
		if (usable(capabilities, CapabilityCode.STORE_FINANCIAL_READ)) {
			out.addAll(STORE);
		}
		if (usable(capabilities, CapabilityCode.COMMERCIAL_AREA_READ)) {
			out.addAll(EXTERNAL);
		}

		return List.copyOf(out.size() > MAX ? out.subList(0, MAX) : out);
	}

	private static boolean usable(List<QueryCapability> capabilities, CapabilityCode code) {
		return capabilities.stream().anyMatch(c -> c.code() == code && c.usable());
	}
}
