package com.ssafy.apseogage.simulation.run.application;

import com.ssafy.apseogage.simulation.run.domain.SimulationJob;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationJobRepository;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * lease 가 만료된 실행의 복구 (Spec 승인 설계 — 시스템 복구는 같은 Job 을 유지한다).
 *
 * <p>워커가 죽으면 heartbeat 가 끊기고 lease 가 만료된다. 그 Job 을:
 * <ul>
 *   <li>취소 요청이 있었으면 → {@code CANCELLED} 로 확정한다 (다시 돌릴 이유가 없다)
 *   <li>아니면 → {@code QUEUED} 로 되돌리고 <b>같은 jobId 로</b> 실행 요청 이벤트를 다시 적재한다.
 *       사용자 재시도(FR-JOB-005)와 다르다 — 새 Job 을 만들지 않는다
 * </ul>
 *
 * <p>복구 시 계산 자체는 반복될 수 있다. 그래도 <b>최종 결과 확정은 한 번만</b> 허용된다 —
 * 다음 claim 이 attempt 를 올리므로 죽었던 워커가 살아 돌아와 결과를 쓰려 해도
 * {@code attemptNo} 불일치로 거부된다.
 *
 * <p>Job 하나당 별도 트랜잭션이다. 한 건의 복구 실패가 나머지를 막지 않는다.
 */
@Service
public class SimulationJobLeaseRecovery {

	private static final Logger log = LoggerFactory.getLogger(SimulationJobLeaseRecovery.class);

	/** 한 번에 복구할 최대 건수. RUNNING 은 원래 소수다. */
	static final int BATCH_SIZE = 50;

	private final SimulationJobRepository repository;
	private final SimulationJobIntake intake;
	private final TransactionTemplate transaction;
	private final Clock clock;

	public SimulationJobLeaseRecovery(SimulationJobRepository repository,
			SimulationJobIntake intake, TransactionTemplate transaction, Clock clock) {
		this.repository = repository;
		this.intake = intake;
		this.transaction = transaction;
		this.clock = clock;
	}


	/** @return 복구(재큐 또는 취소 확정)한 건수 */
	public int recoverExpired() {
		List<SimulationJob> expired = repository.findExpiredLeases(
				clock.instant(), Limit.of(BATCH_SIZE));

		int recovered = 0;
		for (SimulationJob job : expired) {
			try {
				Boolean done = transaction.execute(status -> recoverOne(job));
				if (Boolean.TRUE.equals(done)) {
					recovered++;
				}
			} catch (RuntimeException e) {
				log.warn("lease 복구 실패 — 다음 주기에 다시 시도한다 jobId={}",
						job.getPublicId(), e);
			}
		}
		return recovered;
	}

	private boolean recoverOne(SimulationJob job) {
		if (job.getCancelRequestedAt() != null) {
			// 취소가 요청된 실행이 죽었다 — 되살리지 않고 취소를 확정한다 (FR-JOB-008).
			int confirmed = repository.confirmCancelled(job.getPublicId(), clock.instant());
			if (confirmed == 1) {
				log.info("만료 lease 취소 확정 jobId={}", job.getPublicId());
			}
			return confirmed == 1;
		}


		// attempt 조건으로, 스캔과 이 UPDATE 사이에 상태가 바뀐 Job(완료·새 claim)을 건드리지 않는다.
		int requeued = repository.requeueExpired(
				job.getPublicId(), job.getAttemptNo(), clock.instant());
		if (requeued == 0) {
			return false;
		}

		// 같은 트랜잭션으로 실행 요청 이벤트를 다시 적재한다 — 재큐만 하고 이벤트가 없으면
		// 아무 워커도 다시 잡지 않는다. 중복 전달은 Consumer 멱등과 claim 조건이 방어한다.
		intake.appendJobRequestedEvent(job, "lease-recovery");
		log.info("만료 lease 재큐 jobId={} attempt={}", job.getPublicId(), job.getAttemptNo());
		return true;
	}
}
