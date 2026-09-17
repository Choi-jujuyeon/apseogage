package com.ssafy.apseogage.simulation.ai.chat.application;

import com.ssafy.apseogage.simulation.ai.chat.domain.QueryCapability;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.CapabilityCode;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.CapabilityReason;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * "무엇을 도와줄 수 있어?" 의 답 ({@code S15P21A308-453}).
 *
 * <p><b>이 답을 LLM 이 지어내면 안 된다.</b> 정답은 이미 서버가 갖고 있다 —
 * {@code capabilities[]} 다. 모델에게 맡기면 "세금 신고도 도와드려요" 처럼 없는
 * 기능을 말하고, 사장님은 그 말을 믿고 헛걸음한다. 지금 답변이 부실한 것보다
 * 나쁘다.
 *
 * <p>그래서 역할을 나눈다. <b>무엇을 말할지는 여기가 정하고, 어떻게 말할지만
 * LLM 이 정한다.</b> 이 목록 밖의 기능을 쓰지 말라고 프롬프트가 지시한다.
 *
 * <p>가용 여부가 바뀌면 답도 따라 바뀐다. 상권 자료가 빠지면 비교를 말하지 않는다.
 */
public final class CapabilityPhrases {

	/** 쓸 수 있을 때 무엇을 물어볼 수 있는지. */
	private static final Map<CapabilityCode, String> AVAILABLE =
			new EnumMap<>(CapabilityCode.class);

	/** 쓸 수 없을 때 무엇이 막혔는지. 사장님이 할 수 있는 행동이 이유마다 다르다. */
	private static final Map<CapabilityReason, String> BLOCKED =
			new EnumMap<>(CapabilityReason.class);

	static {
		AVAILABLE.put(CapabilityCode.STORE_FINANCIAL_READ,
				"내 가게의 매출·재료비·인건비·임대료·순현금흐름과 현재 현금 잔액");
		AVAILABLE.put(CapabilityCode.PLAN_RESULT_READ,
				"저장한 계획대로 갔을 때의 최저 잔액·안전마진·기말 잔액과 달별 흐름");
		AVAILABLE.put(CapabilityCode.COMMERCIAL_AREA_READ,
				"우리 동네 같은 업종의 점포당 평균 매출과 내 가게의 비교");

		BLOCKED.put(CapabilityReason.NO_DATA_AVAILABLE, "아직 쌓인 자료가 없습니다");
		BLOCKED.put(CapabilityReason.CAPABILITY_NOT_INTEGRATED, "아직 연동되지 않았습니다");
		BLOCKED.put(CapabilityReason.DATA_SOURCE_DISCONNECTED,
				"연결이 끊어져 있습니다. 연결 센터에서 다시 이어 주세요");
		BLOCKED.put(CapabilityReason.EXTERNAL_SOURCE_CONSENT_REQUIRED,
				"지금은 외부 자료를 쓸 수 없습니다");
		BLOCKED.put(CapabilityReason.EXTERNAL_PROVIDER_UNAVAILABLE,
				"제공 기관이 응답하지 않습니다");
		BLOCKED.put(CapabilityReason.DATA_STALE, "자료가 오래됐습니다");
	}

	private CapabilityPhrases() {
	}

	/**
	 * 지금 답할 수 있는 것.
	 *
	 * <p>{@code DEGRADED} 도 포함한다 — 일부가 빠질 뿐 답은 나온다.
	 */
	public static List<String> answerable(List<QueryCapability> capabilities) {
		List<String> out = new ArrayList<>();
		for (QueryCapability capability : capabilities) {
			if (capability.usable()) {
				String phrase = AVAILABLE.get(capability.code());
				if (phrase != null) {
					out.add(phrase);
				}
			}
		}
		return List.copyOf(out);
	}

	/**
	 * 지금 쓸 수 없는 것과 그 이유.
	 *
	 * <p>사유를 문구로 옮기지 못하면 그 항목을 <b>뺀다</b>. "쓸 수 없습니다" 만
	 * 말하면 사장님이 할 수 있는 것이 없어 안내가 아니라 통보가 된다.
	 */
	public static List<String> unavailable(List<QueryCapability> capabilities) {
		List<String> out = new ArrayList<>();
		for (QueryCapability capability : capabilities) {
			if (capability.usable()) {
				continue;
			}
			String what = AVAILABLE.get(capability.code());
			String why = BLOCKED.get(capability.reasonCode());
			if (what != null && why != null) {
				out.add(what + " — " + why);
			}
		}
		return List.copyOf(out);
	}
}
