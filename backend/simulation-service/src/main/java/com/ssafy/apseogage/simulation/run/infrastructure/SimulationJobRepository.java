package com.ssafy.apseogage.simulation.run.infrastructure;

import com.ssafy.apseogage.simulation.run.domain.JobStatus;
import com.ssafy.apseogage.simulation.run.domain.SimulationJob;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Job 상태 전이는 <b>전부 조건부 UPDATE 다.</b>
 *
 * <p>취소 vs 완료, A vs B 워커, 새 시도 vs 이전 워커의 늦은 쓰기 — 모든 경합의 승자를
 * WHERE 절이 원자적으로 결정한다 (FR-JOB-008, 계약 §JOB-04).
 * 갱신 건수 0 은 "졌다" 는 뜻이고 예외가 아니다.
 */
public interface SimulationJobRepository extends JpaRepository<SimulationJob, Long> {

	/** 외부에는 publicId 만 노출하므로 조회도 이 값으로 한다. */
	Optional<SimulationJob> findByPublicId(String publicId);

	/**
	 * 조회 권한 경계 (NFR-007). 타 사업장 Job 은 존재 여부도 숨긴다 —
	 * 호출자는 empty 를 {@code 404} 로 처리한다.
	 */
	Optional<SimulationJob> findByPublicIdAndBusinessId(String publicId, long businessId);

	/**
	 * 멱등 판정 조회 (FR-JOB-006). DB UNIQUE 와 같은 범위여야
	 * "조회에서 못 찾았는데 INSERT 에서 충돌" 을 동시 접수 경합으로 해석할 수 있다.
	 */
	Optional<SimulationJob> findByBusinessIdAndOperationScopeAndIdempotencyKey(
			long businessId, String operationScope, String idempotencyKey);

	/**
	 * 키가 달라도 같은 계산이면 실행 중 Job 으로 병합한다 (FR-JOB-006,
	 * 계약 §키가 다른 실행 중 중복 요청).
	 *
	 * <p>{@code QUEUED}·{@code RUNNING} 으로 한정한다 — 끝난 계산과 같은 요청을 다시 하는 것은
	 * 정상적인 재실행이다. 조회 범위는 {@code simulation_job_active_request_uq} 부분 UNIQUE 와
	 * 같아야 충돌을 경합으로 해석할 수 있다.
	 */
	@Query("""
			SELECT j FROM SimulationJob j
			WHERE j.businessId = :businessId
			  AND j.operationScope = :operationScope
			  AND j.requestHash = :requestHash
			  AND j.status IN (com.ssafy.apseogage.simulation.run.domain.JobStatus.QUEUED,
			                   com.ssafy.apseogage.simulation.run.domain.JobStatus.RUNNING)
			""")
	Optional<SimulationJob> findActiveByRequestHash(
			@Param("businessId") long businessId,
			@Param("operationScope") String operationScope,
			@Param("requestHash") String requestHash);

	// ─────────────────────────────────────────────────────────
	// 실행 워커 (Consumer)
	// ─────────────────────────────────────────────────────────

	/**
	 * {@code QUEUED -> RUNNING} 실행 자격 획득.
	 *
	 * <p>attempt 를 올리고 lease 를 잡는다. 이후의 모든 워커 쓰기(heartbeat·진행률·완료)는
	 * {@code (workerId, attemptNo)} 가 맞아야 통과한다 — lease 만료로 복구된 Job 에
	 * 이전 워커가 늦게 쓰는 것을 거부하는 장치다.
	 */
	@Modifying(clearAutomatically = true)
	@Query("""
			UPDATE SimulationJob j
			   SET j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.RUNNING,
			       j.workerId = :workerId,
			       j.attemptNo = j.attemptNo + 1,
			       j.leaseExpiresAt = :leaseUntil,
			       j.startedAt = :now,
			       j.currentStage = 'PREPARING',
			       j.processedCount = 0,
			       j.totalCount = null,
			       j.updatedAt = :now
			 WHERE j.publicId = :publicId
			   AND j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.QUEUED
			""")
	int claimForRun(@Param("publicId") String publicId, @Param("workerId") String workerId,
			@Param("leaseUntil") Instant leaseUntil, @Param("now") Instant now);


	/** lease 연장. 현재 시도의 워커만 통과한다. */
	@Modifying(clearAutomatically = true)
	@Query("""
			UPDATE SimulationJob j
			   SET j.leaseExpiresAt = :leaseUntil, j.updatedAt = :now
			 WHERE j.publicId = :publicId
			   AND j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.RUNNING
			   AND j.workerId = :workerId
			   AND j.attemptNo = :attemptNo
			""")
	int heartbeat(@Param("publicId") String publicId, @Param("workerId") String workerId,
			@Param("attemptNo") int attemptNo, @Param("leaseUntil") Instant leaseUntil,
			@Param("now") Instant now);

	/**
	 * 진행 정보 갱신 (FR-JOB-004). {@code totalCount} 는 모르면 null 그대로 둔다.
		 */
	@Modifying(clearAutomatically = true)
	@Query("""
			UPDATE SimulationJob j
			   SET j.currentStage = :stage,
			       j.processedCount = :processedCount,
			       j.totalCount = :totalCount,
			       j.updatedAt = :now
			 WHERE j.publicId = :publicId
			   AND j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.RUNNING
			   AND j.workerId = :workerId
			   AND j.attemptNo = :attemptNo
			""")
	int updateProgress(@Param("publicId") String publicId, @Param("workerId") String workerId,
			@Param("attemptNo") int attemptNo, @Param("stage") String stage,
			@Param("processedCount") int processedCount, @Param("totalCount") Integer totalCount,
			@Param("now") Instant now);

	/**
	 * 성공 확정. <b>취소 요청이 먼저 확정된 Job 은 성공을 공개하지 않는다</b> (계약 §JOB-04) —
	 * {@code cancelRequestedAt IS NULL} 조건이 그 중재다. 0 이면 취소가 이겼거나 이전 워커다.
	 */
	@Modifying(clearAutomatically = true)
	@Query("""
			UPDATE SimulationJob j
			   SET j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.SUCCEEDED,
			       j.completedAt = :now, j.leaseExpiresAt = null, j.updatedAt = :now
			 WHERE j.publicId = :publicId
			   AND j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.RUNNING
			   AND j.workerId = :workerId
			   AND j.attemptNo = :attemptNo
			   AND j.cancelRequestedAt IS NULL
			""")
	int completeSuccess(@Param("publicId") String publicId, @Param("workerId") String workerId,
			@Param("attemptNo") int attemptNo, @Param("now") Instant now);

	/** 실패 확정. {@code retryable} 이 사용자 재시도 가능 여부다 (FR-JOB-005). */
	@Modifying(clearAutomatically = true)
	@Query("""
			UPDATE SimulationJob j
			   SET j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.FAILED,
			       j.errorCode = :errorCode, j.errorMessage = :errorMessage,
			       j.retryable = :retryable,
			       j.completedAt = :now, j.leaseExpiresAt = null, j.updatedAt = :now
			 WHERE j.publicId = :publicId
			   AND j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.RUNNING
			   AND j.workerId = :workerId
			   AND j.attemptNo = :attemptNo
			   AND j.cancelRequestedAt IS NULL
			""")
	int completeFailure(@Param("publicId") String publicId, @Param("workerId") String workerId,
			@Param("attemptNo") int attemptNo, @Param("errorCode") String errorCode,
			@Param("errorMessage") String errorMessage, @Param("retryable") boolean retryable,
			@Param("now") Instant now);

	// ─────────────────────────────────────────────────────────
	// 취소 (FR-JOB-008)
	// ─────────────────────────────────────────────────────────

	/** QUEUED 는 즉시 CANCELLED 다. businessId 를 조건에 넣어 권한 경계를 DB 까지 가져간다. */
	@Modifying(clearAutomatically = true)
	@Query("""
			UPDATE SimulationJob j
			   SET j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.CANCELLED,
			       j.cancelRequestedAt = :now, j.cancelledAt = :now, j.updatedAt = :now
			 WHERE j.publicId = :publicId
			   AND j.businessId = :businessId
			   AND j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.QUEUED
			""")
	int cancelQueued(@Param("publicId") String publicId,
			@Param("businessId") long businessId, @Param("now") Instant now);

	/** RUNNING 취소 요청 기록. 이미 요청됐으면 0 — 반복 요청도 202 로 답하면 된다. */
	@Modifying(clearAutomatically = true)
	@Query("""
			UPDATE SimulationJob j
			   SET j.cancelRequestedAt = :now, j.updatedAt = :now
			 WHERE j.publicId = :publicId
			   AND j.businessId = :businessId
			   AND j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.RUNNING
			   AND j.cancelRequestedAt IS NULL
			""")
	int requestCancel(@Param("publicId") String publicId,
			@Param("businessId") long businessId, @Param("now") Instant now);

	/** 워커가 확인 지점에서 중단한 뒤 CANCELLED 로 확정한다. */
	@Modifying(clearAutomatically = true)
	@Query("""
			UPDATE SimulationJob j
			   SET j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.CANCELLED,
			       j.cancelledAt = :now, j.leaseExpiresAt = null, j.updatedAt = :now
			 WHERE j.publicId = :publicId
			   AND j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.RUNNING
			   AND j.cancelRequestedAt IS NOT NULL
			""")
	int confirmCancelled(@Param("publicId") String publicId, @Param("now") Instant now);

	// ─────────────────────────────────────────────────────────
	// lease 만료 복구
	// ─────────────────────────────────────────────────────────

	/** 복구 후보. RUNNING 인데 lease 가 지난 것들이다. */
	@Query("""
			SELECT j FROM SimulationJob j
			 WHERE j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.RUNNING
			   AND j.leaseExpiresAt < :now
			 ORDER BY j.leaseExpiresAt ASC
			""")
	List<SimulationJob> findExpiredLeases(@Param("now") Instant now, Limit limit);

	/**
	 * 만료된 실행을 QUEUED 로 되돌린다 — <b>같은 Job 유지</b>(시스템 복구, FR-JOB-005).
	 * attempt 는 보존한다. 다음 워커의 claim 이 attempt 를 올리므로
	 * 죽은 워커가 살아 돌아와도 {@code attemptNo} 불일치로 쓰기가 거부된다.
	 */
	@Modifying(clearAutomatically = true)
	@Query("""
			UPDATE SimulationJob j
			   SET j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.QUEUED,
			       j.leaseExpiresAt = null, j.currentStage = null, j.updatedAt = :now
			 WHERE j.publicId = :publicId
			   AND j.status = com.ssafy.apseogage.simulation.run.domain.JobStatus.RUNNING
			   AND j.attemptNo = :attemptNo
			   AND j.leaseExpiresAt < :now
			""")
	int requeueExpired(@Param("publicId") String publicId,
			@Param("attemptNo") int attemptNo, @Param("now") Instant now);


	// ─────────────────────────────────────────────────────────
	// JOB-02 진행 중 Job 목록 (FR-JOB-004)
	// ─────────────────────────────────────────────────────────

	/**
	 * 사업장의 진행 중 Job.
	 *
	 * <p>미등록 {@code jobId} 를 {@code QUEUED} 로 추정하지 않게 된 뒤로는(OQ-012),
	 * 화면이 새로고침으로 jobId 를 잃으면 <b>이 목록 없이는 진행 중 작업을 되찾을 수 없다.</b>
	 *
	 * <p>{@code businessId} 를 조건에 넣어 사업장 격리를 DB 까지 가져간다 (NFR-007).
	 */
	@Query("""
			SELECT j FROM SimulationJob j
			 WHERE j.businessId = :businessId
			   AND j.status IN (com.ssafy.apseogage.simulation.run.domain.JobStatus.QUEUED,
			                    com.ssafy.apseogage.simulation.run.domain.JobStatus.RUNNING)
			 ORDER BY j.requestedAt DESC
			""")
	List<SimulationJob> findActiveByBusinessId(@Param("businessId") long businessId, Limit limit);
}
