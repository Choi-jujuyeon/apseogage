package com.ssafy.apseogage.simulation.run;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.simulation.PostgresTestSupport;
import com.ssafy.apseogage.simulation.common.event.EventEnvelope;
import com.ssafy.apseogage.simulation.common.event.Topics;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake;
import com.ssafy.apseogage.simulation.run.application.SimulationJobQuery;
import com.ssafy.apseogage.simulation.run.domain.JobStatus;
import com.ssafy.apseogage.simulation.run.infrastructure.ProcessedEventRepository;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationJobRepository;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Job 접수 경로 — Scenario 쪽 (FR-JOB-001, FR-JOB-004, E2E-09).
 *
 * <p>Edge 쪽은 {@code SimulationJobAcceptanceTest} 가 본다. 여기서는 그 이벤트를 받은 뒤를 본다.
 *
 * <ul>
 *   <li>CONSUME 후 {@code SimulationRun(QUEUED)} 생성
 *   <li><b>레코드 생성 전 상태 조회에 404 가 아니라 {@code QUEUED}</b> — E2E-09
 *   <li>Redis 매핑이 사라진 뒤 같은 키가 다시 와도 Job 이 두 개 생기지 않는다
 *   <li>Edge 는 {@code simulation} 스키마에 쓰지 않는다 — Job 레코드는 여기서만 만들어진다
 * </ul>
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestSupport.class)
class SimulationJobIntakeTest {

	private static final long BUSINESS_ID = 77L;
	private static final long STORE_ID = 42L;

	@Autowired
	private SimulationJobIntake intake;

	@Autowired
	private SimulationJobQuery query;

	@Autowired
	private SimulationJobRepository jobs;

	@Autowired
	private ProcessedEventRepository processed;

	@BeforeEach
	void reset() {
		jobs.deleteAll();
		processed.deleteAll();
	}

	private static EventEnvelope envelope(UUID eventId) {
		return new EventEnvelope(eventId, Topics.SIMULATION_JOB_REQUESTED,
				EventEnvelope.CURRENT_SCHEMA_VERSION,
				Instant.parse("2026-03-02T00:00:00Z"), BUSINESS_ID, Map.of());
	}

	/**
	 * Job 요청 payload.
	 *
	 * <p>{@code scenarioVersionId} 를 넣지 않는다. {@code SCENARIO_VERSION} 에 FK 가 걸려 있어
	 * 실제 시나리오를 먼저 만들어야 하는데, 그건 이 테스트의 관심사가 아니다.
	 * Job 접수 자체는 시나리오 없이도 되어야 한다 — 기준 미래(baseline) 시뮬레이션이 그 경우다.
	 */
	private static Map<String, Object> payload(UUID jobId, String key) {
		return Map.of(
				"jobId", jobId.toString(),
				"storeId", STORE_ID,
				"idempotencyKey", key);
	}

	@Nested
	@DisplayName("FR-JOB-001 — CONSUME 후 Job 생성")
	class Intake {

		@Test
		@DisplayName("접수된 Job 의 상태는 QUEUED 다")
		void createsQueuedJob() {
			UUID jobId = UUID.randomUUID();
			intake.onJobRequested(envelope(UUID.randomUUID()), payload(jobId, "key-1"));

			var job = jobs.findByPublicJobId(jobId).orElseThrow();
			assertThat(job.getStatus()).isEqualTo(JobStatus.QUEUED);
			assertThat(job.getBusinessId()).isEqualTo(BUSINESS_ID);
			assertThat(job.getStoreId())
					.as("기획서 §77 — 시뮬레이션은 매장 단위다")
					.isEqualTo(STORE_ID);
		}

		@Test
		@DisplayName("jobId 는 Edge 가 발급한 값을 그대로 쓴다 — 여기서 새로 만들지 않는다")
		void usesEdgeIssuedJobId() {
			// 여기서 새로 만들면 Edge 가 이미 사용자에게 준 jobId 와 달라져
			// 상태 조회가 영원히 QUEUED 로 보인다.
			UUID jobIdFromEdge = UUID.randomUUID();
			intake.onJobRequested(envelope(UUID.randomUUID()), payload(jobIdFromEdge, "key-2"));

			assertThat(jobs.findByPublicJobId(jobIdFromEdge)).isPresent();
		}

		@Test
		@DisplayName("requestedAt 은 Edge 가 요청받은 시각이다 — Consumer 처리 시각이 아니다")
		void requestedAtIsDomainTime() {
			UUID jobId = UUID.randomUUID();
			intake.onJobRequested(envelope(UUID.randomUUID()), payload(jobId, "key-3"));

			assertThat(jobs.findByPublicJobId(jobId).orElseThrow().getRequestedAt())
					.isEqualTo(Instant.parse("2026-03-02T00:00:00Z"));
		}
	}

	@Nested
	@DisplayName("FR-JOB-006 — 중복 접수 차단")
	class Deduplication {

		@Test
		@DisplayName("같은 이벤트를 두 번 받아도 Job 은 하나다")
		void duplicateEventCreatesOneJob() {
			UUID eventId = UUID.randomUUID();
			UUID jobId = UUID.randomUUID();

			intake.onJobRequested(envelope(eventId), payload(jobId, "key-4"));
			intake.onJobRequested(envelope(eventId), payload(jobId, "key-4"));

			assertThat(jobs.count()).isEqualTo(1);
		}

		@Test
		@DisplayName("Redis 매핑이 사라져 새 eventId 로 다시 와도 Job 이 두 개 생기지 않는다")
		void redisLossDoesNotDuplicateJob() {
			// Redis TTL 만료·재시작이면 Edge 가 새 jobId 로 새 이벤트를 보낸다.
			// 그때 막는 것은 simulation_job.idempotency_key 의 UNIQUE 다.
			intake.onJobRequested(envelope(UUID.randomUUID()),
					payload(UUID.randomUUID(), "same-key"));
			intake.onJobRequested(envelope(UUID.randomUUID()),
					payload(UUID.randomUUID(), "same-key"));

			assertThat(jobs.count())
					.as("Redis 는 빠른 경로이고 DB 제약이 최종 방어선이다")
					.isEqualTo(1);
		}
	}

	@Nested
	@DisplayName("E2E-09 — 레코드 생성 전 상태 조회")
	class StatusBeforeRecordExists {

		@Test
		@DisplayName("Scenario 가 아직 소비하지 않은 jobId 도 404 가 아니라 QUEUED 다")
		void unknownJobIdIsQueuedNotMissing() {
			UUID jobIdEdgeJustIssued = UUID.randomUUID();

			assertThat(jobs.findByPublicJobId(jobIdEdgeJustIssued))
					.as("아직 레코드가 없는 상태")
					.isEmpty();

			assertThat(query.statusOf(jobIdEdgeJustIssued))
					.as("Edge 가 202 로 접수했는데 '없는 작업' 이라고 답하면 화면이 거짓말을 한다")
					.isEqualTo(JobStatus.QUEUED);
		}

		@Test
		@DisplayName("소비된 뒤에는 실제 레코드의 상태를 돌려준다")
		void afterIntakeReturnsRealStatus() {
			UUID jobId = UUID.randomUUID();
			intake.onJobRequested(envelope(UUID.randomUUID()), payload(jobId, "key-5"));

			assertThat(query.statusOf(jobId)).isEqualTo(JobStatus.QUEUED);
			assertThat(jobs.findByPublicJobId(jobId)).isPresent();
		}
	}
}
