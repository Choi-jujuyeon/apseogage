package com.ssafy.apseogage.simulation.run.application;

import com.ssafy.apseogage.simulation.run.domain.JobStatus;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationJobRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Job 상태 조회 (FR-JOB-004, E2E-09).
 *
 * <p><b>레코드가 없다고 404 를 주지 않는다.</b>
 *
 * <p>Edge 가 {@code 202 Accepted} 를 돌려준 직후 사용자가 상태를 물으면,
 * Scenario 가 아직 이벤트를 소비하지 않아 레코드가 없을 수 있다.
 * 이때 404 를 주면 화면은 "없는 작업" 으로 처리하는데, 사실 접수는 됐다.
 * 그래서 <b>모르는 jobId 는 {@code QUEUED}</b> 로 답한다.
 *
 * <p>이 선택의 대가: 완전히 존재하지 않는 jobId 도 {@code QUEUED} 로 보인다.
 * 그래도 이쪽이 낫다 — 접수된 작업을 "없다" 고 하는 쪽이 사용자에게 더 나쁘고,
 * jobId 는 Edge 가 발급한 UUID 라 사용자가 임의로 만들어낼 값이 아니다.
 */
@Service
public class SimulationJobQuery {

	private final SimulationJobRepository repository;

	public SimulationJobQuery(SimulationJobRepository repository) {
		this.repository = repository;
	}

	@Transactional(readOnly = true)
	public JobStatus statusOf(UUID publicJobId) {
		return repository.findByPublicJobId(publicJobId)
				.map(job -> job.getStatus())
				.orElse(JobStatus.QUEUED);
	}
}
