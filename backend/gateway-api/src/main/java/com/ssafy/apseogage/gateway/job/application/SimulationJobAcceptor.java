package com.ssafy.apseogage.gateway.job.application;

import com.ssafy.apseogage.gateway.common.event.EventEnvelope;
import com.ssafy.apseogage.gateway.common.event.Topics;
import com.ssafy.apseogage.gateway.job.domain.JobAcceptance;
import com.ssafy.apseogage.gateway.job.infrastructure.JobIdempotencyStore;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Simulation Job 접수 (FR-JOB-003, FR-JOB-006, 아키텍처 v41).
 *
 * <p><b>Edge 는 시뮬레이션을 돌리지 않는다.</b> Kafka 로 요청만 넘기고
 * {@code 202 Accepted} 와 {@code jobId} 를 즉시 반환한다.
 *
 * <p>동기로 처리하면 두 가지가 깨진다.
 * <ol>
 *   <li>최적화 탐색은 초 단위가 걸린다. HTTP 커넥션을 그동안 붙잡고 있으면
 *       동시 사용자가 늘 때 Edge 의 스레드가 먼저 고갈된다
 *   <li>Scenario 가 밀릴 때 Kafka 가 완충해 준다. 직접 호출이면 그 부하가 Edge 로 역류한다
 *       (아키텍처 v41 backpressure)
 * </ol>
 *
 * <p>Edge 는 {@code simulation} 스키마에 직접 쓰지 않는다. Job 레코드는 Scenario 가 만든다.
 */
@Service
public class SimulationJobAcceptor {

	private final JobIdempotencyStore idempotencyStore;
	private final JobRequestSender sender;
	private final Clock clock;

	public SimulationJobAcceptor(JobIdempotencyStore idempotencyStore,
			JobRequestSender sender, Clock clock) {
		this.idempotencyStore = idempotencyStore;
		this.sender = sender;
		this.clock = clock;
	}

	/**
	 * Job 을 접수한다.
	 *
	 * @param idempotencyKey 클라이언트가 만든 재시도 식별자. 같은 키는 같은 jobId 를 받는다
	 */
	public JobAcceptance accept(long businessId, long storeId, long scenarioVersionId,
			String idempotencyKey) {

		// 이미 접수된 요청이면 새 Job 을 만들지 않는다.
		Optional<UUID> existing = idempotencyStore.find(businessId, idempotencyKey);
		if (existing.isPresent()) {
			return JobAcceptance.existing(existing.get());
		}

		UUID jobId = UUID.randomUUID();

		// SET NX. 여기서 지면 그 사이 다른 요청이 먼저 잡은 것이므로 그쪽 jobId 를 돌려준다.
		if (!idempotencyStore.reserve(businessId, idempotencyKey, jobId)) {
			return JobAcceptance.existing(
					idempotencyStore.find(businessId, idempotencyKey).orElse(jobId));
		}

		sender.send(new EventEnvelope(
				UUID.randomUUID(),
				Topics.SIMULATION_JOB_REQUESTED,
				EventEnvelope.CURRENT_SCHEMA_VERSION,
				clock.instant(),
				businessId,
				Map.of(
						"jobId", jobId.toString(),
						"storeId", storeId,
						"scenarioVersionId", scenarioVersionId,
						"idempotencyKey", idempotencyKey)));

		return JobAcceptance.accepted(jobId);
	}

	/** Kafka 전송. 테스트에서 갈아끼운다. */
	public interface JobRequestSender {
		void send(EventEnvelope envelope);
	}
}
