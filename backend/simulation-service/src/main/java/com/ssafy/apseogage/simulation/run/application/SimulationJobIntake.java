package com.ssafy.apseogage.simulation.run.application;

import com.ssafy.apseogage.simulation.common.config.KafkaConsumerErrorConfig.UnsupportedSchemaVersionException;
import com.ssafy.apseogage.simulation.common.event.EventEnvelope;
import com.ssafy.apseogage.simulation.run.domain.JobStatus;
import com.ssafy.apseogage.simulation.run.domain.ProcessedEvent;
import com.ssafy.apseogage.simulation.run.domain.SimulationJob;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationJobRepository;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code SIMULATION_JOB_REQUESTED} 를 받아 Job 을 만든다 (FR-JOB-001, FR-JOB-004).
 *
 * <p>Edge 는 이벤트를 던지고 {@code 202} 를 반환했다. 여기서 실제 레코드가 생긴다.
 * 그 사이에 사용자가 상태를 조회하면 레코드가 없는데, 그때 404 를 주면 안 된다 —
 * 접수는 됐기 때문이다. {@link SimulationJobQuery} 가 {@code QUEUED} 를 돌려준다.
 *
 * <p>멱등성 판정과 Job 생성이 <b>한 트랜잭션</b>이다.
 * Job 생성이 실패하면 멱등성 기록도 롤백되어 다시 시도된다.
 */
@Service
public class SimulationJobIntake {

	private static final Logger log = LoggerFactory.getLogger(SimulationJobIntake.class);

	public static final String PROCESSOR = "scenario-job-intake";
	public static final String PROCESSOR_VERSION = "1.0.0";

	private static final int MAX_SCHEMA_VERSION = EventEnvelope.CURRENT_SCHEMA_VERSION;

	private final IdempotencyGuard guard;
	private final SimulationJobRepository repository;
	private final Clock clock;

	public SimulationJobIntake(IdempotencyGuard guard, SimulationJobRepository repository,
			Clock clock) {
		this.guard = guard;
		this.repository = repository;
		this.clock = clock;
	}

	@Transactional
	public void onJobRequested(EventEnvelope envelope, Map<String, Object> payload) {
		if (!envelope.isSupportedBy(MAX_SCHEMA_VERSION)) {
			throw new UnsupportedSchemaVersionException(
					envelope.eventType(), envelope.schemaVersion(), MAX_SCHEMA_VERSION);
		}

		if (!guard.claim(envelope, PROCESSOR, PROCESSOR_VERSION, ProcessedEvent.Mode.LIVE)) {
			log.debug("이미 처리한 Job 요청이다 eventId={}", envelope.eventId());
			return;
		}

		UUID publicJobId = UUID.fromString((String) payload.get("jobId"));
		String idempotencyKey = (String) payload.get("idempotencyKey");

		// Redis 매핑이 사라진 뒤 같은 키가 새 eventId 로 올 수 있다.
		// 그때는 새 Job 을 만들지 않는다 — DB 의 UNIQUE 가 최종 방어선이다.
		Optional<SimulationJob> existing = repository.findByIdempotencyKey(idempotencyKey);
		if (existing.isPresent()) {
			log.info("같은 idempotency key 의 Job 이 이미 있다 key={} jobId={}",
					idempotencyKey, existing.get().getPublicJobId());
			return;
		}

		repository.save(SimulationJob.queued(
				publicJobId,
				envelope.businessId(),
				((Number) payload.get("storeId")).longValue(),
				payload.get("scenarioVersionId") == null
						? null : ((Number) payload.get("scenarioVersionId")).longValue(),
				idempotencyKey,
				envelope.occurredAt(),
				clock.instant()));
	}

	/** 접수 직후 상태는 항상 QUEUED 다. */
	public JobStatus initialStatus() {
		return JobStatus.QUEUED;
	}
}
