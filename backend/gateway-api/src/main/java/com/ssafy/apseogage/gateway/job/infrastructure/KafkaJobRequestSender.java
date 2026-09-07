package com.ssafy.apseogage.gateway.job.infrastructure;

import com.ssafy.apseogage.gateway.common.event.EventEnvelope;
import com.ssafy.apseogage.gateway.common.event.Topics;
import com.ssafy.apseogage.gateway.job.application.SimulationJobAcceptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * {@code SIMULATION_JOB_REQUESTED} 발행.
 *
 * <p>Edge 는 Outbox 를 쓰지 않는다. Outbox 는 <b>DB 변경과 이벤트를 한 트랜잭션으로 묶기</b> 위한 것인데,
 * Edge 는 여기서 DB 를 바꾸지 않는다 (매핑은 Redis, Job 레코드는 Scenario 소유).
 * 묶을 트랜잭션이 없으므로 Outbox 를 넣으면 복잡도만 는다.
 *
 * <p>발행에 실패하면 예외가 올라가 클라이언트가 5xx 를 받고 재시도한다.
 * 같은 idempotency key 로 오므로 Job 이 중복 생성되지 않는다.
 */
@Component
public class KafkaJobRequestSender implements SimulationJobAcceptor.JobRequestSender {

	private final KafkaTemplate<String, String> kafkaTemplate;
	private final ObjectMapper objectMapper;

	public KafkaJobRequestSender(KafkaTemplate<String, String> kafkaTemplate,
			ObjectMapper objectMapper) {
		this.kafkaTemplate = kafkaTemplate;
		this.objectMapper = objectMapper;
	}

	@Override
	public void send(EventEnvelope envelope) {
		kafkaTemplate.send(Topics.SIMULATION_JOB_REQUESTED, envelope.kafkaKey(),
				objectMapper.writeValueAsString(envelope)).join();
	}
}
