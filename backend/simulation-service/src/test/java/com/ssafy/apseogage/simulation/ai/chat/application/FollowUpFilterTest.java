package com.ssafy.apseogage.simulation.ai.chat.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.simulation.ai.toolgateway.domain.CapabilityCode;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.CapabilityStatus;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** LLM 이 제안한 이어서 물어보기 중 답할 수 있는 것만 남는다 (Spec 2026-09-26-chat-demo-polish-2 5). */
class FollowUpFilterTest {

	private static Map<CapabilityCode, CapabilityStatus> available(CapabilityCode... codes) {
		Map<CapabilityCode, CapabilityStatus> out = new EnumMap<>(CapabilityCode.class);
		for (CapabilityCode code : CapabilityCode.values()) out.put(code, CapabilityStatus.UNAVAILABLE);
		for (CapabilityCode code : codes) out.put(code, CapabilityStatus.AVAILABLE);
		return out;
	}

	@Test
	@DisplayName("운영 리허설의 답할 수 없는 질문을 버린다 — 공사 기간·방법·원인 조언")
	void dropsUnanswerable() {
		List<String> kept = FollowUpFilter.answerable(List.of(
				"공사 기간은 얼마나 걸릴까요?",
				"인건비를 줄이는 방법을 볼까요?",
				"매출을 늘리는 방법은 뭐가 있을까요?",
				"매출이 줄어든 원인이 뭘까요?",
				"재료비 비중은 어때?"), available(CapabilityCode.values()));

		assertThat(kept).containsExactly("재료비 비중은 어때?");
	}

	@Test
	@DisplayName("쓸 수 없는 기능의 질문은 버린다")
	void dropsTopicsOfUnavailableCapabilities() {
		List<String> kept = FollowUpFilter.answerable(List.of(
				"우리 동네 같은 업종 평균이랑 비교하면 어때?",
				"최근 알림 알려줘",
				"이번 달 순현금흐름은 얼마야?"), available(CapabilityCode.STORE_FINANCIAL_READ));

		assertThat(kept).containsExactly("이번 달 순현금흐름은 얼마야?");
	}

	@Test
	@DisplayName("주제어가 없는 질문은 버리고 세 개까지만 남긴다")
	void keepsAtMostThree() {
		List<String> kept = FollowUpFilter.answerable(List.of(
				"다른 궁금한 점이 있으신가요?",
				"매출은 얼마야?", "재료비는 얼마야?", "인건비는 얼마야?", "임대료는 얼마야?"),
				available(CapabilityCode.values()));

		assertThat(kept).containsExactly("매출은 얼마야?", "재료비는 얼마야?", "인건비는 얼마야?");
	}
}
