package com.ssafy.apseogage.simulation.ai.whatif.domain;

import java.util.Objects;

/**
 * 답변 아래 버튼 하나 (Spec 2026-09-26-ai-chat-demo-upgrade §E).
 *
 * <p><b>화면 이동만 한다.</b> 버튼을 눌러도 서버는 아무것도 저장하지 않는다 — 시뮬레이션 화면으로
 * 가서 사장님이 직접 카드를 넣고 저장한다 (FR-AI-020). 그래서 {@code type} 은
 * {@code OPEN_SIMULATION} 하나뿐이다.
 *
 * @param payload 사장님이 말한 카드 초안. 화면이 채워 보여 줄 값이다
 */
public record AnswerAction(String type, String label, Draft payload) {

	public static final String OPEN_SIMULATION = "OPEN_SIMULATION";

	public AnswerAction {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(label, "label");
		Objects.requireNonNull(payload, "payload");
	}

	public static AnswerAction openSimulation(Draft draft) {
		return new AnswerAction(OPEN_SIMULATION, "이 계획으로 시뮬레이션 열기", draft);
	}

	/**
	 * 모르는 값은 {@code null} 이다. 추정해서 채우지 않는다.
	 *
	 * @param amount 원 단위. 반복 카드면 한 달 금액
	 */
	public record Draft(String presetId, String title, Long amount, String startMonth, Integer durationMonths) {
	}
}
