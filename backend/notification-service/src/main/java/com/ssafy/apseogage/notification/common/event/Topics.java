package com.ssafy.apseogage.notification.common.event;

/**
 * Kafka 토픽 이름.
 *
 * <p>문자열을 코드에 흩뿌리면 오타가 나고, {@code auto.create.topics.enable=false} 라
 * Producer 는 실패하고 Consumer 는 영원히 기다린다. 여기 한 곳에서만 쓴다.
 *
 * <p>토픽 생성은 {@code infra/kafka/create-topics.sh} 가 한다.
 */
public final class Topics {

	/** Edge -> Scenario. Job 접수 (FR-JOB-003, 아키텍처 v41) */
	public static final String SIMULATION_JOB_REQUESTED = "SIMULATION_JOB_REQUESTED";

	/** Financial -> Scenario. Twin 갱신 -> 재평가 (FR-RES-011) */
	public static final String FINANCIAL_TWIN_UPDATED = "FINANCIAL_TWIN_UPDATED";

	/** Financial -> Notification. 이상 탐지 (FR-ALERT-008) */
	public static final String ANOMALY_DETECTED = "ANOMALY_DETECTED";

	/** Scenario -> Notification. 위험도 변화 (FR-ALERT-002) */
	public static final String SCENARIO_RISK_CHANGED = "SCENARIO_RISK_CHANGED";

	// TRANSACTION_CLASSIFICATION_CORRECTED 는 만들지 않는다.
	// 분류 정정도 결국 Twin 을 바꾸므로 FINANCIAL_TWIN_UPDATED 의 changeReason 으로 표현한다.
	// 토픽을 늘리면 Consumer 가 두 토픽 사이의 순서를 맞춰야 하는데 그건 보장할 수 없다.

	/** 재시도 상한을 넘긴 메시지가 가는 곳. 조용히 버리지 않는다. */
	public static String deadLetter(String topic) {
		return topic + ".DLT";
	}

	private Topics() {
	}
}
