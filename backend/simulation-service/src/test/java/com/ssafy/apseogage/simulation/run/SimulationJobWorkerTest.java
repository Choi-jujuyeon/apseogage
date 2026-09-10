package com.ssafy.apseogage.simulation.run;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.simulation.PostgresTestSupport;
import com.ssafy.apseogage.simulation.outbox.infrastructure.OutboxEventRepository;
import com.ssafy.apseogage.simulation.run.application.SimulationJobCancel;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.IntakeCommand;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.JobType;
import com.ssafy.apseogage.simulation.run.application.SimulationJobLeaseRecovery;
import com.ssafy.apseogage.simulation.run.application.SimulationJobQuery;
import com.ssafy.apseogage.simulation.run.application.SimulationJobWorker;
import com.ssafy.apseogage.simulation.run.domain.JobFailure;
import com.ssafy.apseogage.simulation.run.domain.JobStatus;
import com.ssafy.apseogage.simulation.run.domain.SimulationJob;
import com.ssafy.apseogage.simulation.run.domain.SimulationResult;
import com.ssafy.apseogage.simulation.run.infrastructure.JobQueueMetrics;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationJobRepository;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationResultRepository;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationRunRepository;
import com.ssafy.apseogage.simulation.run.support.StubTwinSnapshotPort;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Limit;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * INF-004 — Worker 실행 (Spec 2026-09-09-inf-004-simulation-job-worker-execution).
 *
 * <p>테스트 프로파일은 {@code apseogage.job.executor=direct} 다 — dispatch 가 호출 스레드에서 끝까지 돈다.
 * 그래서 "언제 끝나는지" 를 기다리지 않고 바로 단언한다. Twin 은 {@link StubTwinSnapshotPort} 다.
 *
 * <p>확인하는 것:
 * <ul>
 *   <li>정상 흐름: QUEUED → 실행 → Run + Result + SUCCEEDED 가 한 트랜잭션. resultRef 노출
 *   <li>결정론: 같은 입력 두 번 → 원 단위 동일 (NFR-001)
 *   <li>실패 분류와 retryable (계약 §실패와 결과)
 *   <li>사업장당 RUNNING 하나. 끝나면 다음 QUEUED 를 이어서 돈다
 *   <li>확인 지점에서 취소를 발견하면 결과를 공개하지 않는다 (FR-JOB-008)
 *   <li>실행 시도 3회 소진 → FAILED WORKER_INTERRUPTED
 * </ul>
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestSupport.class, StubTwinSnapshotPort.Config.class})
class SimulationJobWorkerTest {

	private static final long BUSINESS_ID = 77L;
	private static final long STORE_ID = 42L;
	private static final String SCENARIO_ID = "scn_01JAV8Q3M7XKPZ9WY2RTBCDEF";

	@Autowired SimulationJobIntake intake;
	@Autowired SimulationJobWorker worker;
	@Autowired SimulationJobQuery query;
	@Autowired SimulationJobCancel cancel;
	@Autowired SimulationJobLeaseRecovery recovery;
	@Autowired SimulationJobRepository jobs;
	@Autowired SimulationRunRepository runs;
	@Autowired SimulationResultRepository results;
	@Autowired OutboxEventRepository outbox;
	@Autowired StubTwinSnapshotPort twins;
	@Autowired TransactionTemplate tx;
	@Autowired JobQueueMetrics metrics;
	@Autowired MeterRegistry meters;

	@BeforeEach
	void reset() {
		cleanRunsAndResults();
		jobs.deleteAll();
		outbox.deleteAll();
		twins.reset();
	}

	/**
	 * Run·Result 는 Job 을 FK 로 참조한다. 여기서 만든 행을 남겨두면 다른 테스트 클래스의
	 * {@code jobs.deleteAll()} 이 FK 위반으로 깨진다 — 실행을 일으키는 테스트가 스스로 치운다.
	 */
	@AfterEach
	void cleanRunsAndResults() {
		results.deleteAll();
		runs.deleteAll();
	}

	private String accepted(String key, JobType type, Map<String, Object> input) {
		return intake.accept(new IntakeCommand(BUSINESS_ID, STORE_ID, SCENARIO_ID, type,
				7L, 18L, input, key, "req-" + key)).jobId();
	}

	private String accepted(String key) {
		return accepted(key, JobType.SIMULATION, Map.of("horizonMonths", 12, "minimumReserve", 500_000));
	}

	private SimulationJob job(String id) {
		return jobs.findByPublicId(id).orElseThrow();
	}

	@Nested
	@DisplayName("정상 흐름 — PREPARING → CALCULATING → SAVING → SUCCEEDED")
	class HappyPath {

		@Test
		@DisplayName("실행이 끝나면 Run·Result 가 저장되고 Job 은 SUCCEEDED 다 — 한 트랜잭션")
		void runsToCompletion() {
			String jobId = accepted("w-ok");

			worker.dispatch(jobId);

			SimulationJob done = job(jobId);
			assertThat(done.getStatus()).isEqualTo(JobStatus.SUCCEEDED);
			assertThat(done.getCurrentStage()).isEqualTo("SAVING");
			assertThat(done.getUnit()).isEqualTo("RESULT");
			assertThat(done.getProcessedCount()).isEqualTo(1);
			assertThat(done.getTotalCount()).isEqualTo(1);
			assertThat(done.getLeaseExpiresAt()).as("끝난 Job 은 lease 가 없다").isNull();

			assertThat(runs.findBySimulationJobId(done.getSimulationJobId())).isPresent();
			SimulationResult result = results.findByJobId(done.getSimulationJobId()).orElseThrow();
			assertThat(result.getRiskVerdict()).as("30만원×12 유출이 100만원을 넘으므로 Cash Gap 이 있다")
					.isEqualTo("CASH_GAP");
			assertThat(result.getMaximumShortfall()).isEqualTo(-result.getMinimumBalance());
			assertThat(result.getSafetyMargin()).isEqualTo(result.getMinimumBalance() - 500_000L);
			assertThat(twins.fetchCount()).as("1 Run = 1 Twin Snapshot (CLAUDE.md §6)").isEqualTo(1);
		}

		@Test
		@DisplayName("공개 식별자는 등록된 접두어만 쓴다 — Run 은 bsl_, Result 는 res_ (PublicId.Prefix)")
		void publicIdsUseRegisteredPrefixes() {
			String jobId = accepted("w-id");
			worker.dispatch(jobId);

			long internalId = job(jobId).getSimulationJobId();
			assertThat(runs.findBySimulationJobId(internalId).orElseThrow().getPublicId())
					.as("simulation_run 의 접두어는 BASELINE 이다. 없는 접두어를 지어내지 않는다")
					.startsWith("bsl_");
			assertThat(results.findByJobId(internalId).orElseThrow().getPublicId()).startsWith("res_");
		}

		@Test
		@DisplayName("JOB-01 은 SUCCEEDED 에 resultRef(SIMULATION_RESULT) 를 붙인다")
		void detailExposesResultRef() {
			String jobId = accepted("w-ref");
			worker.dispatch(jobId);

			var detail = query.findFor(BUSINESS_ID, jobId).orElseThrow();
			assertThat(detail.status()).isEqualTo(JobStatus.SUCCEEDED);
			assertThat(detail.resultRef()).isNotNull();
			assertThat(detail.resultRef().type()).isEqualTo("SIMULATION_RESULT");
			assertThat(detail.resultRef().id()).startsWith("res_");
			assertThat(detail.progress().unit()).isEqualTo("RESULT");
			assertThat(detail.error()).isNull();
		}

		@Test
		@DisplayName("같은 입력 두 번 → 원 단위까지 같은 결과 (NFR-001)")
		void deterministic() {
			String a = accepted("w-det-a");
			worker.dispatch(a);
			// 첫 Job 이 끝났으므로 같은 본문이라도 새 키는 새 실행이다 (병합은 QUEUED/RUNNING 만).
			String b = accepted("w-det-b");
			worker.dispatch(b);

			SimulationResult ra = results.findByJobId(job(a).getSimulationJobId()).orElseThrow();
			SimulationResult rb = results.findByJobId(job(b).getSimulationJobId()).orElseThrow();
			assertThat(rb.getMinimumBalance()).isEqualTo(ra.getMinimumBalance());
			assertThat(rb.getMaximumShortfall()).isEqualTo(ra.getMaximumShortfall());
			assertThat(rb.getSafetyMargin()).isEqualTo(ra.getSafetyMargin());
			assertThat(rb.getEndingBalance()).isEqualTo(ra.getEndingBalance());
			assertThat(rb.getFirstCashGapAt()).isEqualTo(ra.getFirstCashGapAt());
		}

		@Test
		@DisplayName("입력 minimumReserve 가 없으면 0원 — Reserve 위반 없이 Cash Gap 만 판정한다")
		void reserveDefaultsToZero() {
			String jobId = accepted("w-res0", JobType.SIMULATION, Map.of());
			worker.dispatch(jobId);

			SimulationResult r = results.findByJobId(job(jobId).getSimulationJobId()).orElseThrow();
			assertThat(r.getSafetyMargin()).isEqualTo(r.getMinimumBalance());
		}
	}

	@Nested
	@DisplayName("실패 분류 — 코드와 retryable 이 고정이다 (계약 §실패와 결과)")
	class Failures {

		@Test
		@DisplayName("Financial 장애 → TWIN_SERVICE_UNAVAILABLE, 재시도 가능")
		void twinUnavailable() {
			twins.mode(StubTwinSnapshotPort.Mode.UNAVAILABLE);
			String jobId = accepted("w-f1");

			worker.dispatch(jobId);

			var detail = query.findFor(BUSINESS_ID, jobId).orElseThrow();
			assertThat(detail.status()).isEqualTo(JobStatus.FAILED);
			assertThat(detail.error().code()).isEqualTo(JobFailure.TWIN_SERVICE_UNAVAILABLE.name());
			assertThat(detail.error().retryable()).isTrue();
			assertThat(detail.error().message()).doesNotContain("stub", "Exception");
			assertThat(results.count()).as("실패에 결과가 있을 수 없다").isZero();
		}

		@Test
		@DisplayName("고정 Twin 버전이 없다 → SNAPSHOT_NOT_FOUND, 재시도 불가. 최신으로 대체하지 않는다")
		void twinNotFound() {
			twins.mode(StubTwinSnapshotPort.Mode.NOT_FOUND);
			String jobId = accepted("w-f2");

			worker.dispatch(jobId);

			var error = query.findFor(BUSINESS_ID, jobId).orElseThrow().error();
			assertThat(error.code()).isEqualTo(JobFailure.SNAPSHOT_NOT_FOUND.name());
			assertThat(error.retryable()).isFalse();
		}

		@Test
		@DisplayName("입력 범위 위반 → INVALID_JOB_INPUT, 재시도 불가. Twin 을 부르지도 않는다")
		void invalidInput() {
			String jobId = accepted("w-f3", JobType.SIMULATION, Map.of("horizonMonths", 24));

			worker.dispatch(jobId);

			var error = query.findFor(BUSINESS_ID, jobId).orElseThrow().error();
			assertThat(error.code()).isEqualTo(JobFailure.INVALID_JOB_INPUT.name());
			assertThat(error.retryable()).isFalse();
			assertThat(twins.fetchCount()).isZero();
		}

		@Test
		@DisplayName("아직 실행 경로가 없는 OPTIMIZATION 은 재시도 불가 실패다 — 재시도 버튼을 띄우지 않는다")
		void optimizationNotYetSupported() {
			String jobId = accepted("w-f4", JobType.OPTIMIZATION, Map.of());

			worker.dispatch(jobId);

			var error = query.findFor(BUSINESS_ID, jobId).orElseThrow().error();
			assertThat(error.code()).isEqualTo(JobFailure.ENGINE_EXECUTION_FAILED.name());
			assertThat(error.retryable()).isFalse();
		}
	}

	@Nested
	@DisplayName("동시성 — 사업장당 RUNNING 하나, 끝나면 다음을 이어서 돈다")
	class Concurrency {

		@Test
		@DisplayName("사업장에 RUNNING 이 있으면 선점하지 않고 QUEUED 로 남긴다")
		void oneRunningPerBusiness() {
			String first = accepted("w-c1");
			String second = accepted("w-c2", JobType.SIMULATION, Map.of("horizonMonths", 6));
			// 다른 워커가 first 를 잡고 있는 상태를 만든다.
			tx.executeWithoutResult(s -> jobs.claimForRun(first, "other-worker",
					Instant.now().plusSeconds(60), Instant.now()));

			worker.dispatch(second);

			assertThat(job(second).getStatus()).as("조건부 UPDATE 가 0 을 돌려 물러난다").isEqualTo(JobStatus.QUEUED);
			assertThat(job(first).getStatus()).isEqualTo(JobStatus.RUNNING);
		}

		@Test
		@DisplayName("RUNNING 이 끝나면 같은 사업장의 다음 QUEUED 를 골라 실행한다")
		void nextQueuedRunsAfterCompletion() {
			String first = accepted("w-c3");
			String second = accepted("w-c4", JobType.SIMULATION, Map.of("horizonMonths", 6));
			tx.executeWithoutResult(s -> jobs.claimForRun(first, "other-worker",
					Instant.now().plusSeconds(60), Instant.now()));
			worker.dispatch(second); // 밀린다
			assertThat(job(second).getStatus()).isEqualTo(JobStatus.QUEUED);

			// first 가 끝났다 (다른 워커가 성공 확정).
			tx.executeWithoutResult(s -> jobs.completeSuccess(first, "other-worker", 1, Instant.now()));

			assertThat(worker.dispatchNextFor(BUSINESS_ID)).isTrue();
			assertThat(job(second).getStatus()).isEqualTo(JobStatus.SUCCEEDED);
			assertThat(worker.dispatchNextFor(BUSINESS_ID)).as("더 이상 QUEUED 가 없다").isFalse();
		}

		@Test
		@DisplayName("스윕 조회가 QUEUED 가 있는 사업장을 돌려준다 — 밀린 Job 을 되찾는 유일한 경로다")
		void sweepFindsBusinessesWithQueued() {
			// 스케줄러는 테스트에서 꺼져 있어 이 쿼리(DISTINCT + Limit)가 실행된 적이 없다.
			String mine = accepted("w-c7");
			intake.accept(new IntakeCommand(88L, STORE_ID, SCENARIO_ID, JobType.SIMULATION,
					7L, 18L, Map.of(), "w-c8", "req-w-c8"));

			assertThat(jobs.findBusinessIdsWithQueued(Limit.of(50)))
					.containsExactlyInAnyOrder(BUSINESS_ID, 88L);

			worker.dispatch(mine);

			assertThat(jobs.findBusinessIdsWithQueued(Limit.of(50)))
					.as("끝난 Job 의 사업장은 더 이상 대상이 아니다")
					.containsExactly(88L);
		}

		@Test
		@DisplayName("사업장이 다르면 서로 막지 않는다")
		void differentBusinessesRunIndependently() {
			String mine = accepted("w-c5");
			String other = intake.accept(new IntakeCommand(88L, STORE_ID, SCENARIO_ID, JobType.SIMULATION,
					7L, 18L, Map.of(), "w-c6", "req-w-c6")).jobId();
			tx.executeWithoutResult(s -> jobs.claimForRun(mine, "other-worker",
					Instant.now().plusSeconds(60), Instant.now()));

			worker.dispatch(other);

			assertThat(job(other).getStatus()).isEqualTo(JobStatus.SUCCEEDED);
		}
	}

	@Nested
	@DisplayName("관측성 — 큐 지표와 복구 횟수 (계약 §INF-004 관측성)")
	class Metrics {

		@Test
		@DisplayName("대기 수·최장 대기 시간·만료 lease 수를 잰다")
		void queueGauges() {
			metrics.refresh();
			assertThat(metrics.queued()).isZero();
			assertThat(metrics.oldestQueuedAgeSeconds()).as("대기가 없으면 0 이다").isZero();
			assertThat(metrics.staleLeases()).isZero();

			accepted("w-m1");
			accepted("w-m2", JobType.SIMULATION, Map.of("horizonMonths", 6));
			metrics.refresh();
			assertThat(metrics.queued()).isEqualTo(2);
			assertThat(metrics.oldestQueuedAgeSeconds()).isGreaterThanOrEqualTo(0);

			// 죽은 워커 — lease 가 이미 지났는데 RUNNING 이다. 복구를 기다리는 상태다.
			String dead = accepted("w-m3", JobType.SIMULATION, Map.of("horizonMonths", 3));
			tx.executeWithoutResult(s -> jobs.claimForRun(dead, "dead-worker",
					Instant.now().minusSeconds(10), Instant.now()));
			metrics.refresh();
			assertThat(metrics.staleLeases()).as("0 을 유지해야 정상이다 — 쌓이면 복구가 멈춘 것이다")
					.isEqualTo(1);
		}

		@Test
		@DisplayName("lease 복구 횟수는 카운터에만 남는다 — 재큐된 Job 은 DB 에 흔적이 없다")
		void recoveryCounter() {
			String jobId = accepted("w-m4");
			tx.executeWithoutResult(s -> jobs.claimForRun(jobId, "dead-worker",
					Instant.now().minusSeconds(10), Instant.now()));
			double before = recoveryCount("REQUEUED");

			recovery.recoverExpired();

			assertThat(job(jobId).getStatus()).as("재큐되면 QUEUED 로 돌아가 흔적이 남지 않는다")
					.isEqualTo(JobStatus.QUEUED);
			assertThat(recoveryCount("REQUEUED"))
					.as("그래서 몇 번 죽었는지는 이 카운터에만 있다")
					.isEqualTo(before + 1);
		}

		private double recoveryCount(String outcome) {
			var counter = meters.find("simulation_job_lease_recovery_total")
					.tag("outcome", outcome).counter();
			return counter == null ? 0d : counter.count();
		}
	}

	@Nested
	@DisplayName("취소·복구 — 부분 결과를 공개하지 않는다")
	class CancelAndRecovery {

		@Test
		@DisplayName("Twin 을 읽는 동안 취소가 요청되면 확인 지점에서 멈추고 CANCELLED 로 확정한다")
		void cancelRequestedDuringPreparing() {
			String jobId = accepted("w-x1");
			// 확인 지점 사이에 사용자가 취소를 누른다.
			twins.onFetch(v -> cancel.cancel(BUSINESS_ID, jobId));

			worker.dispatch(jobId);

			SimulationJob done = job(jobId);
			assertThat(done.getStatus()).isEqualTo(JobStatus.CANCELLED);
			assertThat(done.getCancelledAt()).isNotNull();
			assertThat(results.count()).as("취소된 Job 의 결과는 공개하지 않는다").isZero();
			assertThat(runs.count()).isZero();
			assertThat(query.findFor(BUSINESS_ID, jobId).orElseThrow().resultRef()).isNull();
		}

		@Test
		@DisplayName("실행 시도 3회를 다 쓴 만료 lease 는 재큐하지 않고 WORKER_INTERRUPTED 로 확정한다")
		void exhaustedAttemptsFail() {
			String jobId = accepted("w-x2");
			Instant past = Instant.now().minusSeconds(10);
			// attempt 1, 2 는 죽고 복구되고, attempt 3 도 죽는다.
			for (int attempt = 1; attempt <= 3; attempt++) {
				int a = attempt;
				Integer claimed = tx.execute(s -> jobs.claimForRun(jobId, "dead-" + a, past, Instant.now()));
				assertThat(claimed).isEqualTo(1);
				recovery.recoverExpired();
			}

			SimulationJob done = job(jobId);
			assertThat(done.getStatus()).isEqualTo(JobStatus.FAILED);
			assertThat(done.getAttemptNo()).isEqualTo(3);
			assertThat(done.getErrorCode()).isEqualTo(JobFailure.WORKER_INTERRUPTED.name());
			assertThat(done.isRetryable()).as("원인을 고친 뒤 사용자가 새 Job 으로 다시 시도할 수 있다").isTrue();
		}
	}
}
