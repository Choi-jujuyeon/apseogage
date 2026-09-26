package com.ssafy.apseogage.simulation.ai.chat.application;

import com.ssafy.apseogage.simulation.ai.toolgateway.domain.CapabilityCode;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.CapabilityStatus;
import java.util.List;
import java.util.Map;

/**
 * LLM 이 제안한 "이어서 물어보기" 중 <b>챗봇이 실제로 답할 수 있는 것</b>만 남긴다
 * (Spec 2026-09-26-chat-demo-polish-2 5).
 *
 * <p>리허설에서 "공사 기간은 얼마나 걸릴까요?", "인건비를 줄이는 방법을 볼까요?" 가 떴다 — 누르면 답할 자료가 없다.
 * 이 요청에서 쓸 수 있는 기능(내 가게 금융·알림·저장한 계획·상권·가정 계산)의 주제어가 있는 질문만 남기고,
 * 자료로 답할 수 없는 조언·방법·원인·기간 질문은 버린다. 가정 계산 뒤에는 이 필터 대신 서버 템플릿을 쓴다.
 */
public final class FollowUpFilter {

	static final int MAX = 3;

	/** 자료로 답할 수 없는 질문 — 방법·조언·원인·일정. */
	private static final List<String> UNANSWERABLE = List.of(
			"방법", "어떻게 하면", "어떻게 해야", "원인", "조언", "전략", "추천", "공사", "기간은", "걸릴",
			"개선", "노하우", "대책", "해결", "줄이려면", "늘리려면", "줄이는", "늘리는");

	private static final Map<CapabilityCode, List<String>> TOPICS = Map.of(
			CapabilityCode.STORE_FINANCIAL_READ, List.of("매출", "재료비", "인건비", "임대료", "비용", "지출", "순현금",
					"현금", "잔액", "남는", "남은", "입금", "비중", "수입", "원가"),
			CapabilityCode.ALERT_READ, List.of("알림", "이상", "줄었", "늘었", "떨어"),
			CapabilityCode.PLAN_RESULT_READ, List.of("계획", "빠듯", "위험", "안전", "부족"),
			CapabilityCode.COMMERCIAL_AREA_READ, List.of("동네", "상권", "업종", "평균"),
			CapabilityCode.WHAT_IF_SIMULATION, List.of("하면", "뽑으면", "사면", "늘리면", "올리면", "얼마까지",
					"언제 시작", "제일 좋"));

	private FollowUpFilter() {
	}

	public static List<String> answerable(List<String> questions, Map<CapabilityCode, CapabilityStatus> capabilities) {
		return questions.stream()
				.filter(q -> UNANSWERABLE.stream().noneMatch(q::contains))
				.filter(q -> TOPICS.entrySet().stream()
						.anyMatch(t -> capabilities.get(t.getKey()) == CapabilityStatus.AVAILABLE
								&& t.getValue().stream().anyMatch(q::contains)))
				.limit(MAX)
				.toList();
	}
}
