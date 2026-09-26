package com.ssafy.apseogage.simulation.ai.whatif.domain;

import java.util.List;
import java.util.Objects;

/**
 * 대화로 모은 계획 조건 — 화면의 "모은 조건" 카드 (Spec 2026-09-27-chat-agent-and-area-insights, AI-11 {@code collect}).
 *
 * <p><b>값은 가드를 통과한(사장님이 말한) 값만이다.</b> 서버가 찾거나 짐작한 값(한도 금액·최적 시작 달·가정한 시작 달·
 * 가정한 기간)은 {@code null} 이다 (FR-SIM-014, FR-AI-002).
 *
 * @param tool    {@code WHAT_IF_SIMULATE} / {@code WHAT_IF_BEST_START} / {@code WHAT_IF_LIMIT}
 * @param missing 그 도구가 요구하는 것 중 빠진 것({@code WHAT} / {@code AMOUNT} / {@code START_MONTH}). 계산했으면 빈 목록
 */
public record CollectedPlan(String tool, String title, String presetId, Long amount, String startMonth,
		Integer durationMonths, List<String> missing) {

	public CollectedPlan {
		Objects.requireNonNull(tool, "tool");
		missing = List.copyOf(Objects.requireNonNullElse(missing, List.of()));
	}
}
