package com.ssafy.apseogage.simulation.run.application;

import com.ssafy.apseogage.simulation.common.api.PublicId;
import com.ssafy.apseogage.simulation.common.web.RequestIdFilter;
import com.ssafy.apseogage.simulation.engine.application.TwinSnapshotPort;
import com.ssafy.apseogage.simulation.engine.application.TwinSnapshotPort.Fetched;
import com.ssafy.apseogage.simulation.engine.application.TwinSnapshotPort.TwinNotFoundException;
import com.ssafy.apseogage.simulation.engine.application.TwinSnapshotPort.TwinUnavailableException;
import com.ssafy.apseogage.simulation.engine.domain.PlanningPeriod;
import com.ssafy.apseogage.simulation.engine.domain.SimulationEngine;
import com.ssafy.apseogage.simulation.engine.domain.SimulationOutcome;
import com.ssafy.apseogage.simulation.engine.domain.TwinSnapshot;
import com.ssafy.apseogage.simulation.run.domain.JobFailure;
import com.ssafy.apseogage.simulation.run.domain.JobStage;
import com.ssafy.apseogage.simulation.run.domain.ProgressUnit;
import com.ssafy.apseogage.simulation.run.domain.SimulationJob;
import com.ssafy.apseogage.simulation.run.domain.SimulationResult;
import com.ssafy.apseogage.simulation.run.domain.SimulationRun;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationJobRepository;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationResultRepository;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationRunRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Worker Coordinator — 접수된 Job 을 선점하고 끝까지 실행한다
 * (Spec 2026-09-09-inf-004-simulation-job-worker-execution, 계약 §INF-004).
 *
 * <p>순서는 고정이다:
 * <pre>
 *   claim (QUEUED→RUNNING, attempt+1, lease)      ← DB 조건부 UPDATE 가 심판
 *   PREPARING   입력 해석 · Twin 1회 조회          ← 취소·Timeout 확인
 *   CALCULATING Engine 실행 (unit=PERIOD)          ← 취소·Timeout 확인
 *   SAVING      Run + Result + SUCCEEDED 한 트랜잭션  ← 취소가 먼저 확정됐으면 rollback
 *   다음 QUEUED dispatch (같은 사업장)
 * </pre>
 *
 * <p><b>모든 쓰기는 (workerId, attemptNo) 로 검증된다.</b> heartbeat 가 0 을 돌려주면 lease 를 잃은
 * 것이고, 이 실행의 결과는 어디에도 쓰이지 않는다 — 다른 워커가 이미 다시 잡았다.
 *
 * <p>Timeout 은 두 겹이다. 확인 지점마다 마감을 보고(협력적), heartbeat 스레드가 마감을 넘긴 실행을
 * FAILED 로 확정하고 인터럽트한다(강제). Engine 이 멈춰도 Job 이 RUNNING 에 영원히 남지 않는다.
 *
 * <p>로그에는 requestId·jobId·businessId·workerId·attempt 만 싣는다. 입력 원문·금융 원본은 싣지 않는다 (NFR-024, NFR-032).
 */
@Service
public class SimulationJobWorker {

	private static final Logger log = LoggerFactory.getLogger(SimulationJobWorker.class);

	private final SimulationJobRepository jobs;
	private final SimulationRunRepository runs;
	private final SimulationResultRepository results;
	private final TwinSnapshotPort twins;
	private final SimulationEngine engine = new SimulationEngine();
	private final TransactionTemplate tx;
	private final ObjectMapper objectMapper;
	private final Clock clock;
	private final JobWorkerProperties props;
	private final Executor pool;
	private final ScheduledExecutorService heartbeats;
	private final MeterRegistry meters;
	private final String workerId;

	private final AtomicInteger running = new AtomicInteger();

	public SimulationJobWorker(SimulationJobRepository jobs, SimulationRunRepository runs,
			SimulationResultRepository results, TwinSnapshotPort twins, TransactionTemplate tx,
			ObjectMapper objectMapper, Clock clock, JobWorkerProperties props,
			@Qualifier(JobWorkerConfig.EXECUTOR) Executor pool,
			@Qualifier(JobWorkerConfig.HEARTBEAT) ScheduledExecutorService heartbeats,
			MeterRegistry meters,
			@Value("${apseogage.job.worker-id:${spring.application.name:simulation}-${random.uuid}}")
			String workerId) {
		this.jobs = jobs;
		this.runs = runs;
		this.results = results;
		this.twins = twins;
		this.tx = tx;
		this.objectMapper = objectMapper;
		this.clock = clock;
		this.props = props;
		this.pool = pool;
		this.heartbeats = heartbeats;
		this.meters = meters;
		this.workerId = workerId;
		meters.gauge("simulation_jobs_running", running);
	}

	// ─────────────────────────────────────────────────────────
	// 진입점
	// ─────────────────────────────────────────────────────────

	/**
	 * 실행 신호. Consumer 가 부른다. 풀이 꽉 차 거절되면 잃어도 된다 —
	 * Job 은 QUEUED 로 남아 있고 {@link #dispatchNextFor} 스윕이 다시 집는다.
	 */
	public void dispatch(String publicId) {
		try {
			pool.execute(() -> runIfClaimed(publicId));
		} catch (RejectedExecutionException full) {
			log.warn("워커 풀이 가득 차 실행 신호를 미룬다 — 스윕이 다시 집는다 jobId={}", publicId);
			meters.counter("simulation_job_dispatch_rejected_total").increment();
		}
	}

	/**
	 * 같은 사업장의 다음 QUEUED 를 우선순위대로 하나 고른다 (계약 §INF-004 우선순위).
	 * 사업장당 하나 규칙에 밀려 선점에 실패한 Job 은 Kafka 메시지가 이미 소비됐으므로 이 경로만이 그것을 살린다.
	 *
	 * @return 실행 신호를 냈으면 true
	 */
	public boolean dispatchNextFor(long businessId) {
		List<SimulationJob> next = jobs.findNextQueued(businessId, Limit.of(1));
		if (next.isEmpty()) {
			return false;
		}
		dispatch(next.get(0).getPublicId());
		return true;
	}

	public String workerId() {
		return workerId;
	}

	public int runningCount() {
		return running.get();
	}

	// ─────────────────────────────────────────────────────────
	// 실행
	// ─────────────────────────────────────────────────────────

	void runIfClaimed(String publicId) {
		Instant now = clock.instant();
		int claimed;
		try {
			claimed = tx.execute(s -> jobs.claimForRun(publicId, workerId,
					now.plus(props.leaseDuration()), now));
		} catch (DataIntegrityViolationException oneRunningPerBusiness) {
			// 다른 워커가 같은 사업장의 다른 Job 을 먼저 잡았다. 그 Job 이 끝나면 다음 dispatch 가 이걸 집는다.
			log.info("사업장에 이미 RUNNING 이 있어 선점하지 않는다 jobId={}", publicId);
			return;
		}
		if (claimed == 0) {
			log.debug("선점 실패 — 이미 실행 중·종료됨·사업장 점유 jobId={}", publicId);
			return;
		}

		SimulationJob job = jobs.findByPublicId(publicId).orElseThrow();
		running.incrementAndGet();
		try {
			execute(job);
		} finally {
			running.decrementAndGet();
			// 이 사업장의 대기 Job 을 바로 이어서 돌린다. 여기서 안 하면 스윕 주기만큼 늦는다.
			try {
				dispatchNextFor(job.getBusinessId());
			} catch (RuntimeException e) {
				log.warn("다음 Job dispatch 실패 — 스윕이 다시 시도한다 businessId={}", job.getBusinessId(), e);
			}
		}
	}

	private void execute(SimulationJob job) {
		String publicId = job.getPublicId();
		int attempt = job.getAttemptNo();
		Instant startedAt = clock.instant();
		Instant deadline = startedAt.plus(props.timeoutFor(job.getJobType()));
		Execution ctx = new Execution(job, attempt, deadline);

		MDC.put("jobId", publicId);
		MDC.put("businessId", Long.toString(job.getBusinessId()));
		MDC.put("workerId", workerId);
		MDC.put("attempt", Integer.toString(attempt));
		Timer.Sample sample = Timer.start(meters);
		ScheduledFuture<?> heartbeat = heartbeats.scheduleAtFixedRate(
				() -> beat(ctx),
				props.heartbeatInterval().toMillis(), props.heartbeatInterval().toMillis(),
				TimeUnit.MILLISECONDS);
		String outcome = "FAILED";
		try {
			log.info("실행 시작 jobType={} scenarioVersion={} twinVersion={}",
					job.getJobType(), job.getScenarioVersionNo(), job.getTwinVersionId());

			outcome = run(ctx, startedAt);
		} catch (Interrupted i) {
			outcome = i.outcome;
			log.info("실행 중단 outcome={} reason={}", i.outcome, i.getMessage());
		} catch (Failure f) {
			outcome = fail(ctx, f.failure, f.getCause());
		} catch (RuntimeException unexpected) {
			outcome = fail(ctx, JobFailure.ENGINE_EXECUTION_FAILED, unexpected);
		} finally {
			heartbeat.cancel(false);
			// 인터럽트 플래그를 반드시 소거한다. cancel(false) 는 이미 시작된 beat 를 막지 못하므로
			// Timeout 인터럽트가 실행이 끝난 뒤에 도착할 수 있다. 그대로 두면 이 풀 스레드가
			// 플래그를 단 채 다음 Job 을 집고, 그 Job 의 첫 확인 지점이 곧바로 중단돼
			// **아무도 종료를 확정하지 않은 RUNNING** 이 된다 (lease 만료까지 방치).
			Thread.interrupted();
			sample.stop(meters.timer("simulation_job_duration_seconds",
					"jobType", job.getJobType(), "outcome", outcome));
			meters.counter("simulation_job_completed_total",
					"jobType", job.getJobType(), "outcome", outcome).increment();
			log.info("실행 종료 outcome={} durationMs={}", outcome,
					Duration.between(startedAt, clock.instant()).toMillis());
			MDC.remove("jobId");
			MDC.remove("businessId");
			MDC.remove("workerId");
			MDC.remove("attempt");
		}
	}

	/** @return 최종 outcome 라벨 */
	private String run(Execution ctx, Instant startedAt) {
		SimulationJob job = ctx.job;

		// ── PREPARING ─────────────────────────────────────────
		if (!"SIMULATION".equals(job.getJobType())) {
			// OPTIMIZATION 은 후보 엔진(BE-033/035), REEVALUATION 은 Scenario 도메인(OQ-019)이 붙어야 돈다.
			// 재시도해도 결과가 같으므로 retryable=false — 프론트가 의미 없는 재시도 버튼을 띄우지 않는다.
			throw new Failure(JobFailure.ENGINE_EXECUTION_FAILED,
					new UnsupportedOperationException("아직 실행 경로가 없는 jobType: " + job.getJobType()));
		}

		SimulationInput input;
		try {
			input = SimulationInput.parse(readInput(job.getInput()));
		} catch (IllegalArgumentException e) {
			throw new Failure(JobFailure.INVALID_JOB_INPUT, e);
		}

		Fetched fetched;
		try {
			fetched = twins.fetch(job.getBusinessId(), job.getStoreId(), job.getTwinVersionId(),
					requestIdFromMdc());
		} catch (TwinNotFoundException e) {
			throw new Failure(JobFailure.SNAPSHOT_NOT_FOUND, e);
		} catch (TwinUnavailableException e) {
			throw new Failure(JobFailure.TWIN_SERVICE_UNAVAILABLE, e);
		}
		checkpoint(ctx);

		// 최소 유지 잔액은 Snapshot 에 없다 — 접수 입력에서 받은 값으로 덧씌운다 (BR-006).
		TwinSnapshot base = fetched.snapshot();
		TwinSnapshot snapshot = new TwinSnapshot(base.storeId(), base.twinVersion(),
				base.openingBalance(), input.minimumReserve(), base.entries());
		PlanningPeriod period = new PlanningPeriod(fetched.baseDate(),
				PlanningPeriod.DEFAULT_DAILY_DAYS, input.horizonMonths());
		int totalPeriods = period.buckets().size();

		// ── CALCULATING ───────────────────────────────────────
		progress(ctx, JobStage.CALCULATING, ProgressUnit.PERIOD, 0, totalPeriods);
		checkpoint(ctx);
		// 카드가 만든 SCENARIO 흐름은 Scenario 도메인이 붙을 때 입력에서 온다. 지금은 Twin 만으로 기준 미래를 계산한다.
		SimulationOutcome outcome = engine.run(snapshot, period, List.of());
		progress(ctx, JobStage.CALCULATING, ProgressUnit.PERIOD, totalPeriods, totalPeriods);
		checkpoint(ctx);

		// ── SAVING ────────────────────────────────────────────
		progress(ctx, JobStage.SAVING, ProgressUnit.RESULT, 0, 1);
		Instant completedAt = clock.instant();
		Boolean saved;
		try {
			saved = tx.execute(s -> {
				// simulation_run 의 접두어는 BASELINE("bsl_") 이다 — PublicId.Prefix 가
				// "실행 — simulation.simulation_run. 기준 미래도 여기 들어간다" 로 지정해 뒀다.
				// 없는 접두어를 지어내지 않는다 (PublicId.Prefix javadoc).
				SimulationRun run = runs.save(SimulationRun.completed(
						PublicId.generate(PublicId.Prefix.BASELINE).value(),
						job.getSimulationJobId(), fetched.twinVersionId(), job.getJobType(),
						outcome.engineVersion(), job.getInput() == null ? "{}" : job.getInput(),
						startedAt, completedAt));
				results.save(SimulationResult.from(
						PublicId.generate(PublicId.Prefix.RESULT).value(),
						run.getSimulationRunId(), outcome, input.minimumReserve(),
						fetched.baseDate(), completedAt));
				// 저장 완료 → RESULT 1/1 (계약 §JOB-01). 성공 전이와 같은 트랜잭션이라 "1/1 인데 RUNNING" 이 보이지 않는다.
				jobs.updateProgress(job.getPublicId(), workerId, ctx.attempt,
						JobStage.SAVING.name(), ProgressUnit.RESULT.name(), 1, 1, completedAt);
				int confirmed = jobs.completeSuccess(job.getPublicId(), workerId, ctx.attempt, completedAt);
				if (confirmed == 0) {
					// 취소가 먼저 확정됐거나 lease 를 잃었다. 결과를 공개하지 않는다 — 전부 되돌린다 (계약 §JOB-04).
					s.setRollbackOnly();
					return false;
				}
				return true;
			});
		} catch (DataAccessException e) {
			throw new Failure(JobFailure.RESULT_SAVE_FAILED, e);
		}
		if (!Boolean.TRUE.equals(saved)) {
			settleCancelIfRequested(ctx);
			throw new Interrupted("CANCELLED", "취소 또는 lease 상실이 결과보다 먼저 확정됐다");
		}
		return "SUCCEEDED";
	}

	// ─────────────────────────────────────────────────────────
	// 확인 지점 · heartbeat · 실패 확정
	// ─────────────────────────────────────────────────────────

	/**
	 * 안전한 계산 경계에서 취소·Timeout·lease 를 확인한다 (계약 §Lease·Timeout·취소).
	 * Thread 강제 종료를 쓰지 않는다 — 협력적으로 멈춘다.
	 */
	private void checkpoint(Execution ctx) {
		if (ctx.lostLease.get()) {
			throw new Interrupted("LEASE_LOST", "heartbeat 가 거부됐다 — 다른 워커가 잡았다");
		}
		if (clock.instant().isAfter(ctx.deadline)) {
			throw new Failure(JobFailure.JOB_EXECUTION_TIMEOUT, null);
		}
		if (Thread.currentThread().isInterrupted()) {
			throw new Interrupted("TIMEOUT", "heartbeat 스레드가 마감 초과로 중단시켰다");
		}
		Optional<SimulationJob> fresh = jobs.findByPublicId(ctx.job.getPublicId());
		if (fresh.isPresent() && fresh.get().getCancelRequestedAt() != null) {
			settleCancelIfRequested(ctx);
			throw new Interrupted("CANCELLED", "취소 요청을 확인 지점에서 발견했다");
		}
	}

	private void settleCancelIfRequested(Execution ctx) {
		Integer confirmed = tx.execute(s -> jobs.confirmCancelled(ctx.job.getPublicId(), clock.instant()));
		if (Integer.valueOf(1).equals(confirmed)) {
			log.info("취소 확정 — 부분 결과는 공개하지 않는다");
		}
	}

	/** heartbeat 스레드. lease 연장 + 마감 감시. 실행 스레드가 막혀 있어도 돈다. */
	private void beat(Execution ctx) {
		try {
			Instant now = clock.instant();
			if (now.isAfter(ctx.deadline) && ctx.timedOut.compareAndSet(false, true)) {
				// 협력적 확인 지점에 도달하지 못하는 실행 — 강제로 확정하고 스레드를 깨운다.
				fail(ctx, JobFailure.JOB_EXECUTION_TIMEOUT, null);
				ctx.thread.interrupt();
				return;
			}
			Integer extended = tx.execute(s -> jobs.heartbeat(ctx.job.getPublicId(), workerId,
					ctx.attempt, now.plus(props.leaseDuration()), now));
			if (!Integer.valueOf(1).equals(extended)) {
				ctx.lostLease.set(true);
				meters.counter("simulation_job_lease_lost_total").increment();
			}
		} catch (RuntimeException e) {
			// heartbeat 한 번 실패는 다음 주기가 만회한다. lease 는 heartbeat 의 3배다.
			log.warn("heartbeat 실패 jobId={}", ctx.job.getPublicId(), e);
		}
	}

	private void progress(Execution ctx, JobStage stage, ProgressUnit unit, int processed, Integer total) {
		tx.executeWithoutResult(s -> jobs.updateProgress(ctx.job.getPublicId(), workerId, ctx.attempt,
				stage.name(), unit.name(), processed, total, clock.instant()));
	}

	/**
	 * @return outcome 라벨
	 */
	private String fail(Execution ctx, JobFailure failure, Throwable cause) {
		// jobId 를 파라미터로 싣는다 — 이 메서드는 heartbeat 스레드(Timeout 확정)에서도 불리고,
		// 그 스레드에는 MDC 가 없어 MDC 에만 기대면 그 로그만 추적 불가가 된다 (NFR-024).
		String jobId = ctx.job.getPublicId();
		if (cause != null) {
			log.warn("실행 실패 jobId={} code={} retryable={}",
					jobId, failure.name(), failure.retryable(), cause);
		} else {
			log.warn("실행 실패 jobId={} code={} retryable={}",
					jobId, failure.name(), failure.retryable());
		}
		Integer updated = tx.execute(s -> jobs.completeFailure(ctx.job.getPublicId(), workerId,
				ctx.attempt, failure.name(), failure.message(), failure.retryable(), clock.instant()));
		if (!Integer.valueOf(1).equals(updated)) {
			// 취소가 먼저였거나 lease 를 잃었다. 실패도 우리 것이 아니다.
			settleCancelIfRequested(ctx);
		}
		return "FAILED";
	}

	private Map<String, Object> readInput(String json) {
		if (json == null || json.isBlank()) {
			return Map.of();
		}
		try {
			return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
		} catch (RuntimeException e) {
			throw new IllegalArgumentException("입력 Snapshot 을 읽을 수 없다", e);
		}
	}

	private static String requestIdFromMdc() {
		String id = MDC.get(RequestIdFilter.MDC_KEY);
		return id == null ? "worker" : id;
	}

	/** 한 실행의 문맥. heartbeat 스레드와 공유한다. */
	private static final class Execution {
		final SimulationJob job;
		final int attempt;
		final Instant deadline;
		final Thread thread = Thread.currentThread();
		final AtomicBoolean lostLease = new AtomicBoolean();
		final AtomicBoolean timedOut = new AtomicBoolean();

		Execution(SimulationJob job, int attempt, Instant deadline) {
			this.job = job;
			this.attempt = attempt;
			this.deadline = deadline;
		}
	}

	/** 실패 코드가 정해진 중단. {@link #fail} 이 확정한다. */
	private static final class Failure extends RuntimeException {
		final JobFailure failure;

		Failure(JobFailure failure, Throwable cause) {
			super(failure.name(), cause);
			this.failure = failure;
		}
	}

	/** 실패가 아닌 중단 — 취소 확정·lease 상실·이미 확정된 Timeout. 더 쓸 것이 없다. */
	private static final class Interrupted extends RuntimeException {
		final String outcome;

		Interrupted(String outcome, String reason) {
			super(reason);
			this.outcome = outcome;
		}
	}
}
