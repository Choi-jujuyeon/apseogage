package com.ssafy.apseogage.simulation.ai.toolgateway.domain;

import java.util.Map;

/**
 * 조회 전용 Tool. <b>쓰기 Tool 인터페이스는 존재하지 않는다</b> (FR-AI-020).
 *
 * <p>구현체가 상태를 바꾸지 않는다는 것을 타입으로 표현할 방법은 없다. 그래서 대신
 * 이 인터페이스만 두고, 쓰기 작업을 담을 자리를 아예 만들지 않는다. 상태를 바꾸고 싶으면
 * 새 인터페이스와 {@link ToolCode} 항목을 추가해야 하고, 그건 리뷰를 거친다.
 *
 * <p>구현체는 <b>{@link AiRequestContext} 의 범위 안에서만</b> 조회한다.
 * {@code params} 에는 범위 정보가 없다 — 예약 이름은 이미 걷어냈다.
 */
public interface ReadOnlyTool {

	/** 이 구현이 담당하는 Tool. {@code ToolRegistry} 가 이 값으로 찾는다. */
	ToolCode code();

	/**
	 * 조회한다.
	 *
	 * <p>반환값은 <b>Safe Context</b> 여야 한다 — 집계·마스킹된 최소 필드만 담는다
	 * (NFR-034). 원문 계좌번호·인증정보·타 사업장 데이터를 담지 않는다.
	 *
	 * <p>결과가 없으면 예외를 던지지 않고 빈 Map 을 돌려준다. 0건은 오류가 아니다 —
	 * 게이트가 {@link CapabilityReason#NO_DATA_AVAILABLE} 경고로 바꾼다.
	 *
	 * @throws RuntimeException 조회 실패. 게이트가 잡아 {@link ToolOutcome#FAILED} 로 격리한다
	 */
	Map<String, Object> read(AiRequestContext context, Map<String, String> params);
}
