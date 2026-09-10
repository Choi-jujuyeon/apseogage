package com.ssafy.apseogage.simulation.ai.chat.application;

import com.ssafy.apseogage.simulation.ai.chat.domain.ChatQuestion;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.CapabilityCode;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.CapabilityStatus;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ToolCode;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 이 요청에서 어떤 질의 기능을 쓸 수 있는지 판정한다 (Spec 설계 7, {@code AI-10}).
 *
 * <p><b>판정을 요청마다 새로 한다.</b> 외부 자료 동의는 요청 단위이고
 * ({@code FR-AI-017}), 계획 근거는 이 질문이 계획을 지정했는지에 달렸다.
 * 캐시하면 동의하지 않은 질문에 동의한 판정이 적용된다.
 */
@Component
public class CapabilityResolver {

	private final com.ssafy.apseogage.simulation.ai.toolgateway.application.ToolRegistry registry;

	public CapabilityResolver(
			com.ssafy.apseogage.simulation.ai.toolgateway.application.ToolRegistry registry) {
		this.registry = registry;
	}

	/**
	 * 기능별 가용 여부.
	 *
	 * <p>여기서 {@code UNAVAILABLE} 로 판정된 기능은 {@code CapabilityGate} 가 Tool
	 * 실행을 막고, 그 사유가 사용자 경고로 나간다.
	 */
	public Map<CapabilityCode, CapabilityStatus> resolve(ChatQuestion question) {
		Map<CapabilityCode, CapabilityStatus> out = new EnumMap<>(CapabilityCode.class);

		// 계획 근거는 질문이 계획을 지정했을 때만 있다.
		out.put(CapabilityCode.PLAN_RESULT_READ,
				question.hasScenario() ? CapabilityStatus.AVAILABLE : CapabilityStatus.UNAVAILABLE);

		// 내 가게 금융은 FIN-I02 연동 여부다. 구현체 빈이 없으면 주소가 설정되지 않은 것이다.
		out.put(CapabilityCode.STORE_FINANCIAL_READ,
				registry.lookup(ToolCode.STORE_FINANCIAL_READ).isPresent()
						? CapabilityStatus.AVAILABLE : CapabilityStatus.UNAVAILABLE);

		// 외부 상권은 동의가 먼저다. 동의하지 않은 사용자에게 "아직 연동되지 않았습니다"라고
		// 답하면, 동의만 하면 쓸 수 있다는 오해를 준다 (Spec 설계 7).
		out.put(CapabilityCode.COMMERCIAL_AREA_READ,
				question.allowExternalSources()
						&& registry.lookup(ToolCode.COMMERCIAL_AREA_READ).isPresent()
						? CapabilityStatus.AVAILABLE : CapabilityStatus.UNAVAILABLE);

		return out;
	}

	/** 쓸 수 있는 기능이 하나라도 있는지. 하나도 없으면 {@code 422} 다 ({@code FR-AI-016}, {@code FR-AI-018}). */
	public static boolean anyAvailable(Map<CapabilityCode, CapabilityStatus> capabilities) {
		return capabilities.containsValue(CapabilityStatus.AVAILABLE);
	}
}
