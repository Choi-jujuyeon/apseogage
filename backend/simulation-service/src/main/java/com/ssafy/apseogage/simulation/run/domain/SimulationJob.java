package com.ssafy.apseogage.simulation.run.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * 시뮬레이션 실행 요청 (FR-JOB-001~006).
 *
 * <p><b>식별자가 둘이다.</b>
 * <ul>
 *   <li>{@code simulationJobId} (BIGINT) — 내부 PK. {@code SIMULATION_RUN} 이 FK 로 참조한다
 *   <li>{@code publicJobId} (UUID) — 외부에 노출하는 값. <b>Edge 가 발급</b>한다
 * </ul>
 *
 * <p>Edge 가 발급하는 이유: {@code 202 Accepted} 와 함께 jobId 를 즉시 반환해야 하는데
 * (FR-JOB-003), 그 시점에 이 레코드는 아직 없다. Edge 가 BIGINT 를 발급하려면
 * {@code simulation} 스키마의 시퀀스를 당겨야 하고 그건 Data Ownership 위반이다 (V2 주석 참조).
 *
 * <p>{@code idempotencyKey} 에 UNIQUE 가 걸려 있다. Edge 의 Redis 매핑이 사라져도
 * (TTL 만료·재시작) 여기서 중복 생성이 막힌다 —
 * <b>Redis 는 빠른 경로이고 DB 제약이 최종 방어선이다.</b>
 */
@Entity
@Table(name = "simulation_job")
public class SimulationJob {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "simulation_job_id", nullable = false)
	private Long simulationJobId;

	@Column(name = "public_job_id", nullable = false, unique = true)
	private UUID publicJobId;

	@Column(name = "business_id", nullable = false)
	private long businessId;

	@Column(name = "store_id", nullable = false)
	private long storeId;

	@Column(name = "scenario_version_id")
	private Long scenarioVersionId;

	@Column(name = "idempotency_key", length = 255)
	private String idempotencyKey;

	@Column(name = "job_type", nullable = false, length = 30)
	private String jobType;

	@Column(name = "trigger_type", nullable = false, length = 30)
	private String triggerType;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private JobStatus status;

	@Column(name = "progress_percent", nullable = false)
	private int progressPercent;

	@Column(name = "retry_count", nullable = false)
	private int retryCount;

	@Column(name = "max_retries", nullable = false)
	private int maxRetries;

	@Column(name = "generated_candidate_count", nullable = false)
	private int generatedCandidateCount;

	@Column(name = "evaluated_candidate_count", nullable = false)
	private int evaluatedCandidateCount;

	@Column(name = "valid_candidate_count", nullable = false)
	private int validCandidateCount;

	@Column(name = "requested_at", nullable = false)
	private Instant requestedAt;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected SimulationJob() {
		// JPA
	}

	/**
	 * 접수 직후 상태는 항상 {@code QUEUED} 다 (FR-JOB-004).
	 *
	 * @param publicJobId Edge 가 발급해 이벤트에 실어 보낸 값
	 * @param requestedAt Edge 가 요청을 받은 시각. Consumer 가 처리한 시각이 아니다
	 */
	public static SimulationJob queued(UUID publicJobId, long businessId, long storeId,
			Long scenarioVersionId, String idempotencyKey, Instant requestedAt, Instant now) {

		SimulationJob job = new SimulationJob();
		job.publicJobId = publicJobId;
		job.businessId = businessId;
		job.storeId = storeId;
		job.scenarioVersionId = scenarioVersionId;
		job.idempotencyKey = idempotencyKey;
		job.jobType = "SIMULATION";
		job.triggerType = "USER_REQUEST";
		job.status = JobStatus.QUEUED;
		job.progressPercent = 0;
		job.retryCount = 0;
		job.maxRetries = 3;
		job.requestedAt = requestedAt;
		job.createdAt = now;
		job.updatedAt = now;
		return job;
	}

	public Long getSimulationJobId() {
		return simulationJobId;
	}

	public UUID getPublicJobId() {
		return publicJobId;
	}

	public JobStatus getStatus() {
		return status;
	}

	public long getBusinessId() {
		return businessId;
	}

	public long getStoreId() {
		return storeId;
	}

	public String getIdempotencyKey() {
		return idempotencyKey;
	}

	public Instant getRequestedAt() {
		return requestedAt;
	}
}
