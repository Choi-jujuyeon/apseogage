package com.ssafy.apseogage.simulation.run.application;

import com.ssafy.apseogage.simulation.common.config.KafkaConsumerErrorConfig.UnsupportedSchemaVersionException;
import com.ssafy.apseogage.simulation.common.event.EventEnvelope;
import com.ssafy.apseogage.simulation.run.domain.ProcessedEvent;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationJobRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code SIMULATION_JOB_REQUESTED} Consumer 의 실행 진입점 (OQ-012).
 *
 * <p><b>이벤트로 Job 을 만들지 않는다.</b> Job 은 접수 시점에 이미 영속화되어 있고
 * ({@link SimulationJobIntake}), Consumer 는 그 Job 의 <b>실행자</b>다.
 *
 * <p>방어 순서는 계약대로 고정이다 (docs/event-contract.md §4):
 * <ol>
 *   <li>Version Guard — 모르는 봉투 버전은 재시도 없이 DLT
 *   <li>멱등 — 이미 처리한 이벤트는 조용히 종료 (at-least-once 전제, BR-019)
 *   <li>실행 자격 — {@code QUEUED -> RUNNING} 조건부 UPDATE 에서 이긴 워커만 실행.
 *       claim 이 attempt 를 올리고 lease 를 잡는다. 이후의 결과·진행률·heartbeat 는
 *       {@code (workerId, attemptNo)} 로 검증되어 <b>이전 워커의 늦은 쓰기가 거부된다</b>
 * </ol>
 *
 * <p>장기 계산 중 DB 잠금을 유지하지 않는다 — lease 는 행 잠금이 아니라 시각 컬럼이고,
 * {@link SimulationJobLeaseRecovery} 가 만료를 복구한다.
 */
@Service
public class SimulationJobExecutor {

	private static final Logger log = LoggerFactory.getLogger(SimulationJobExecutor.class);

	public static final String PROCESSOR = "simulation-job-executor";
	public static final String PROCESSOR_VERSION = "1.0.0";

	private static final int MAX_SCHEMA_VERSION = EventEnvelope.CURRENT_SCHEMA_VERSION;

	private final IdempotencyGuard guard;
	private final SimulationJobRepository repository;
	private final Clock clock;
	private final String workerId;
	private final Duration leaseDuration;

	public SimulationJobExecutor(IdempotencyGuard guard, SimulationJobRepository repository,
			Clock clock,
			@Value("${apseogage.job.worker-id:${spring.application.name:simulation}-${random.uuid}}")
			String workerId,
			@Value("${apseogage.job.lease-seconds:60}") long leaseSeconds) {
		this.guard = guard;
		this.repository = repository;
		this.clock = clock;
		this.workerId = workerId;
		// lease/heartbeat 주기는 실행 시간 측정에 따른 운영 설정이다 (Spec 승인 설계).
		this.leaseDuration = Duration.ofSeconds(leaseSeconds);
	}

	@Transactional
	public void onJobRequested(EventEnvelope envelope, Map<String, Object> payload) {
		if (!envelope.isSupportedBy(MAX_SCHEMA_VERSION)) {
			throw new UnsupportedSchemaVersionException(
					envelope.eventType(), envelope.schemaVersion(), MAX_SCHEMA_VERSION);
		}

		if (!guard.claim(envelope, PROCESSOR, PROCESSOR_VERSION, ProcessedEvent.Mode.LIVE)) {
			log.debug("이미 처리한 이벤트다 eventId={}", envelope.eventId());
			return;
		}

		String publicId = (String) payload.get("jobId");

		if (repository.findByPublicId(publicId).isEmpty()) {
			// Job 과 Outbox 는 같은 트랜잭션이라 정상 경로에서는 있을 수밖에 없다.
			// 그래도 복제 지연·수동 발행 같은 예외 상황을 위해 재시도 대상으로 던진다 —
			// 예외가 트랜잭션을 롤백시키면 멱등 기록도 함께 풀려 다음 전달에서 다시 시도된다.
			// IllegalArgumentException 은 에러 핸들러가 즉시 DLT 로 보내므로 쓰지 않는다.
			throw new JobRecordNotVisibleException(publicId);
		}

		int claimed = repository.claimForRun(publicId, workerId,
				clock.instant().plus(leaseDuration), clock.instant());
		if (claimed == 0) {
			// 이미 다른 워커가 실행 중이거나 완료·취소된 Job 이다. 재전달의 정상 결말이다.
			log.info("실행 자격을 얻지 못했다 — 중복 전달 또는 종료된 Job 이다 jobId={}", publicId);
			return;
		}

		// 실행 자격 확보. 실제 Simulation·Optimization 계산은 Worker 구현(INF-004) 범위다.
		// Engine 은 이 workerId·attemptNo 문맥으로 heartbeat/updateProgress/completeSuccess 를
		// 호출해야 이전 워커의 쓰기가 거부된다. Engine 이 붙기 전까지 Job 은 RUNNING 에 머물고
		// lease 만료 시 SimulationJobLeaseRecovery 가 QUEUED 로 복구한다.
		log.info("Job 실행 자격 확보 jobId={} worker={} businessId={} eventId={}",
				publicId, workerId, envelope.businessId(), envelope.eventId());
	}

	public String workerId() {
		return workerId;
	}

	/** 접수 트랜잭션이 남긴 Job 이 아직 보이지 않는다 — 재시도 대상 (상한 후 DLT). */
	public static class JobRecordNotVisibleException extends RuntimeException {

		public JobRecordNotVisibleException(String publicId) {
			super("이벤트가 가리키는 Job 레코드가 없다: jobId=" + publicId);
		}
	}
}
