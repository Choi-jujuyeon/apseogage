package com.ssafy.apseogage.simulation.reevaluation.presentation;

import com.ssafy.apseogage.simulation.common.config.KafkaConsumerErrorConfig;
import com.ssafy.apseogage.simulation.common.event.EventEnvelope;
import com.ssafy.apseogage.simulation.common.event.Topics;
import com.ssafy.apseogage.simulation.reevaluation.application.TwinUpdatedReevaluation;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * {@code FINANCIAL_TWIN_UPDATED} 수신 지점 (BE-041,
 * Spec 2026-09-14-be041-active-auto-reevaluation).
 *
 * <p>파싱해서 안쪽으로 넘길 뿐 업무 판단을 하지 않는다 — {@code SimulationJobListener} 와 같은 모양이다.
 *
 * <p>발행측은 <b>Financial {@code batch} 프로파일</b>이다 ({@code docs/event-contract.md} §2).
 * {@code api} 가 발행하면 같은 현실 변화가 두 경로로 전파돼 BR-019 가 깨진다.
 */
@Component
@ConditionalOnProperty(name = "apseogage.kafka.consumer.enabled", havingValue = "true",
		matchIfMissing = true)
@ConditionalOnProperty(name = "apseogage.reevaluation.automatic.enabled", havingValue = "true")
public class FinancialTwinUpdatedListener {

	private static final Logger log = LoggerFactory.getLogger(FinancialTwinUpdatedListener.class);

	private final TwinUpdatedReevaluation reevaluation;
	private final ObjectMapper objectMapper;

	public FinancialTwinUpdatedListener(TwinUpdatedReevaluation reevaluation, ObjectMapper objectMapper) {
		this.reevaluation = reevaluation;
		this.objectMapper = objectMapper;
	}

	@KafkaListener(topics = Topics.FINANCIAL_TWIN_UPDATED)
	public void onMessage(ConsumerRecord<String, String> record) {
		EventEnvelope envelope;
		try {
			envelope = objectMapper.readValue(record.value(), EventEnvelope.class);
		} catch (RuntimeException e) {
			// 구조가 깨진 메시지는 다시 받아도 그대로다. IllegalArgumentException 은 에러 핸들러가
			// 재시도 없이 DLT 로 보낸다 (KafkaConsumerErrorConfig).
			log.error("Envelope 파싱 실패 {}", KafkaConsumerErrorConfig.describe(record), e);
			throw new IllegalArgumentException(
					"Envelope 파싱 실패: " + KafkaConsumerErrorConfig.describe(record), e);
		}

		Map<String, Object> payload = objectMapper.convertValue(
				envelope.payload(), new TypeReference<Map<String, Object>>() {});
		reevaluation.onTwinUpdated(envelope, payload);
	}
}
