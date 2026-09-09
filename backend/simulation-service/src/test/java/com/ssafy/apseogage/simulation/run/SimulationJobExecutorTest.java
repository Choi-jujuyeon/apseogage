package com.ssafy.apseogage.simulation.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.apseogage.simulation.common.api.PublicId;
import com.ssafy.apseogage.simulation.PostgresTestSupport;
import com.ssafy.apseogage.simulation.common.config.KafkaConsumerErrorConfig.UnsupportedSchemaVersionException;
import com.ssafy.apseogage.simulation.common.event.EventEnvelope;
import com.ssafy.apseogage.simulation.common.event.Topics;
import com.ssafy.apseogage.simulation.run.application.SimulationJobExecutor;
import com.ssafy.apseogage.simulation.run.application.SimulationJobExecutor.JobRecordNotVisibleException;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.IntakeCommand;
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
 * Consumer 실행 경로 (OQ-012, BR-019, NFR-003).
 *
 * <p>Consumer 는 접수자가 아니라 <b>실행자</b>다. 확인하는 것:
 * <ul>
 *   <li>영속 접수된 Job 을 {@code QUEUED -> RUNNING} 으로 전이하고 새 Job 을 만들지 않는다
 *   <li>같은 이벤트 재전달(at-least-once)은 두 번째 실행을 만들지 않는다
 *   <li>모르는 봉투 버전은 Version Guard 예외 — 에러 핸들러가 재시도 없이 DLT 로 보낸다
 *   <li>Job 레코드가 안 보이면 재시도 가능한 예외 — 즉시 DLT 형이 아니다
 * </ul>
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestSupport.class)
class SimulationJobExecutorTest {

	private static final long BUSINESS_ID = 77L;
	private static final long STORE_ID = 42L;

	@Autowired
	private SimulationJobIntake intake;

	@Autowired
	private SimulationJobExecutor executor;

	@Autowired
	private SimulationJobRepository jobs;

	@Autowired
	private ProcessedEventRepository processed;

	@BeforeEach
	void reset() {
		jobs.deleteAll();
		processed.deleteAll();
	}

	private String acceptedJobId(String key) {
		return intake.accept(new IntakeCommand(BUSINESS_ID, STORE_ID,
				"scn_01JAV8Q3M7XKPZ9WY2RTBCDEF", SimulationJobIntake.JobType.SIMULATION,
				7L, 18L, Map.of(), key, "req-" + key)).jobId();
	}

	private static EventEnvelope envelope(UUID eventId, int schemaVersion) {
		return new EventEnvelope(eventId, Topics.SIMULATION_JOB_REQUESTED, schemaVersion,
				Instant.parse("2026-03-02T00:00:00Z"), BUSINESS_ID, Map.of());
	}

	private static Map<String, Object> payload(String jobId) {
		return Map.of(
				"jobId", jobId.toString(),
				"jobType", "SIMULATION",
				"storeId", STORE_ID,
				"requestId", "req-x");
	}

	@Nested
	@DisplayName("OQ-012 — Consumer 는 저장된 Job 의 실행자다")
	class Execution {

		@Test
		@DisplayName("접수된 Job 을 RUNNING 으로 전이하고 새 Job 을 만들지 않는다")
		void claimsExistingJob() {
			String jobId = acceptedJobId("key-1");

			executor.onJobRequested(envelope(UUID.randomUUID(),
					EventEnvelope.CURRENT_SCHEMA_VERSION), payload(jobId));

			assertThat(jobs.findByPublicId(jobId).orElseThrow().getStatus())
					.isEqualTo(JobStatus.RUNNING);
			assertThat(jobs.count()).as("이벤트로 Job 을 새로 만들면 접수 ID 와 갈라진다").isEqualTo(1);
		}

		@Test
		@DisplayName("이벤트가 가리키는 Job 레코드가 없으면 재시도 가능한 예외다")
		void missingJobIsRetryable() {
			assertThatThrownBy(() -> executor.onJobRequested(
					envelope(UUID.randomUUID(), EventEnvelope.CURRENT_SCHEMA_VERSION),
					payload(PublicId.generate(PublicId.Prefix.JOB).value())))
					.isInstanceOf(JobRecordNotVisibleException.class)
					.as("IllegalArgumentException 계열이면 에러 핸들러가 즉시 DLT 로 보내버린다")
					.isNotInstanceOf(IllegalArgumentException.class);

			assertThat(processed.count())
					.as("예외 롤백으로 멱등 기록도 풀려야 재전달에서 다시 시도할 수 있다")
					.isZero();
		}
	}

	@Nested
	@DisplayName("BR-019 / NFR-003 — 중복 전달 방어")
	class Idempotency {

		@Test
		@DisplayName("같은 이벤트를 두 번 받아도 실행 전이는 한 번이다")
		void duplicateEventIsSkipped() {
			String jobId = acceptedJobId("key-2");
			UUID eventId = UUID.randomUUID();

			executor.onJobRequested(envelope(eventId,
					EventEnvelope.CURRENT_SCHEMA_VERSION), payload(jobId));
			executor.onJobRequested(envelope(eventId,
					EventEnvelope.CURRENT_SCHEMA_VERSION), payload(jobId));

			assertThat(jobs.findByPublicId(jobId).orElseThrow().getStatus())
					.isEqualTo(JobStatus.RUNNING);
			assertThat(processed.count()).isEqualTo(1);
		}

		@Test
		@DisplayName("다른 eventId 로 와도 이미 RUNNING 인 Job 을 다시 잡지 않는다")
		void redeliveredJobIsNotDoubleClaimed() {
			// Outbox 이중 발행(Publisher 가 A/B 양쪽에서 돌았을 때)이 이 경우다.
			String jobId = acceptedJobId("key-3");

			executor.onJobRequested(envelope(UUID.randomUUID(),
					EventEnvelope.CURRENT_SCHEMA_VERSION), payload(jobId));
			executor.onJobRequested(envelope(UUID.randomUUID(),
					EventEnvelope.CURRENT_SCHEMA_VERSION), payload(jobId));

			var job = jobs.findByPublicId(jobId).orElseThrow();
			assertThat(job.getStatus())
					.as("조건부 UPDATE 에서 진 쪽은 조용히 물러난다 — 예외가 아니다")
					.isEqualTo(JobStatus.RUNNING);
			assertThat(job.getAttemptNo()).as("이미 RUNNING 인 Job 은 다시 선점되지 않는다").isEqualTo(1);
		}
	}

	@Nested
	@DisplayName("Version Guard")
	class VersionGuard {

		@Test
		@DisplayName("모르는 schemaVersion 은 재시도 없이 DLT 로 갈 예외를 던진다")
		void unknownSchemaVersionIsRejected() {
			String jobId = acceptedJobId("key-4");

			assertThatThrownBy(() -> executor.onJobRequested(
					envelope(UUID.randomUUID(), EventEnvelope.CURRENT_SCHEMA_VERSION + 1),
					payload(jobId)))
					.isInstanceOf(UnsupportedSchemaVersionException.class);

			assertThat(jobs.findByPublicId(jobId).orElseThrow().getStatus())
					.as("버전을 모르는 이벤트로 상태를 건드리면 안 된다")
					.isEqualTo(JobStatus.QUEUED);
		}
	}
}
