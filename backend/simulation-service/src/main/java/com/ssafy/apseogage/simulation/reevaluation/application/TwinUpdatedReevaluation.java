package com.ssafy.apseogage.simulation.reevaluation.application;

import com.ssafy.apseogage.simulation.common.config.KafkaConsumerErrorConfig.UnsupportedSchemaVersionException;
import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.event.EventEnvelope;
import com.ssafy.apseogage.simulation.run.application.IdempotencyGuard;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.IntakeCommand;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.IntakeResult;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.JobType;
import com.ssafy.apseogage.simulation.run.domain.ProcessedEvent;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationJobRepository;
import com.ssafy.apseogage.simulation.scenario.infrastructure.JdbcScenarioRepository;
import com.ssafy.apseogage.simulation.scenario.infrastructure.JdbcScenarioRepository.ActivePlan;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * ACTIVE 전용 자동 재평가 (BE-041, Spec 2026-09-14-be041-active-auto-reevaluation).
 *
 * <p>{@code FINANCIAL_TWIN_UPDATED} 를 받아 그 사업장의 <b>ACTIVE 계획 1개만</b> 재평가 Job 으로
 * 접수한다. SAVED 전체를 순회하지 않는다 (FR-RES-021, BR-048,
 * {@code docs/event-contract.md} §2). SAVED 는 사용자가 {@code RES-04} 를 부를 때만 돈다 (BE-039).
 *
 * <p><b>Kafka poll thread 에서 Engine 을 돌리지 않는다.</b> 여기서는 접수까지만 하고 실행은
 * Worker Coordinator 가 한다 (계약 §INF-004). {@code SimulationJobExecutor} 와 같은 구조다.
 *
 * <p>방어 순서는 계약대로 고정이다 ({@code docs/event-contract.md} §4):
 * <ol>
 *   <li>Version Guard — 모르는 봉투 버전은 재시도 없이 DLT
 *   <li>멱등 — 이미 처리한 이벤트는 조용히 종료 (at-least-once 전제, BR-019 · NFR-003)
 *   <li>ACTIVE 조회 — 없으면 정상 종료
 *   <li>이전 Twin 의 대기 자동 재평가 취소 — 최신 Twin 대기 Job 하나로 수렴
 *   <li>접수 — {@code triggerType=TWIN_UPDATED}
 * </ol>
 *
 * <p><b>{@code processing_mode} 는 항상 {@code LIVE} 다.</b> Replay Consumer Group 이 아직 없어
 * 이 경로로 과거 이벤트가 들어올 방법이 없다 (Spec §Event 영향 — "Live/Replay Consumer Group
 * 분리는 이번에 만들지 않는다"). Replay 시 알림 억제는 그 그룹이 생길 때 같이 붙인다 —
 * 지금 Job 에 모드를 나를 컬럼을 추가하면 쓰지 않는 스키마가 먼저 생긴다 (CLAUDE.md §8).
 * (리뷰 M-2 — Spec §구현범위 10·테스트 기준 T-11과의 편차는 위 근거로 의도된 것이다.)
 *
 * <p><b>ACTIVE 계획엔 항상 {@code SAVED_SNAPSHOT} 평가 행이 있다</b> (리뷰 M-3).
 * {@code ScenarioLifecycleService.activate()} 는 {@code status='SAVED'} 를 요구하고,
 * {@code SAVED} 로 가는 유일한 경로인 {@code save()} 가 무조건
 * {@code scenario_evaluation(evaluation_type='SAVED_SNAPSHOT')} 를 먼저 INSERT 한다
 * ({@code JdbcScenarioLifecycleRepository.save}). 따라서 이 클래스가 접수하는 모든 ACTIVE
 * 재평가는 {@code lookupSavedBaseline} 의 비교 기준을 항상 찾는다 — 접수 전 별도 방어를
 * 추가하면 도달 불가능한 분기가 생긴다(ponytail).
 */
@Service
public class TwinUpdatedReevaluation {

	private static final Logger log = LoggerFactory.getLogger(TwinUpdatedReevaluation.class);

	/**
	 * 멱등 키의 {@code processor}. {@code SimulationJobExecutor.PROCESSOR} 와 <b>다른 값</b>이라
	 * 같은 {@code eventId} 를 두 Consumer 가 각자 한 번씩 처리할 수 있다
	 * ({@link ProcessedEvent} javadoc 이 이 경우를 명시한다).
	 */
	public static final String PROCESSOR = "twin-updated-reevaluation";

	/** 처리 로직 버전. 계산이 틀렸다는 것을 나중에 알았을 때 이 값을 올려 과거를 다시 돌린다. */
	public static final String PROCESSOR_VERSION = "1.0.0";

	private static final int MAX_SCHEMA_VERSION = EventEnvelope.CURRENT_SCHEMA_VERSION;

	private final IdempotencyGuard guard;
	private final JdbcScenarioRepository scenarios;
	private final SimulationJobRepository jobs;
	private final SimulationJobIntake intake;
	private final TransactionTemplate transaction;
	private final Clock clock;

	public TwinUpdatedReevaluation(IdempotencyGuard guard, JdbcScenarioRepository scenarios,
			SimulationJobRepository jobs, SimulationJobIntake intake,
			TransactionTemplate transaction, Clock clock) {
		this.guard = guard;
		this.scenarios = scenarios;
		this.jobs = jobs;
		this.intake = intake;
		this.transaction = transaction;
		this.clock = clock;
	}

	/**
	 * 멱등 기록은 <b>짧은 트랜잭션으로 commit 하고</b>, 접수는 그 밖에서 한다.
	 *
	 * <p>순서가 중요하다. 멱등 기록이 commit 되기 전에 접수하면, 이후 예외로 기록만 풀렸을 때
	 * 재전달이 같은 이벤트로 Job 을 두 번 만들려 든다. commit 뒤에 접수하면 그 창이 없다 —
	 * {@code SimulationJobExecutor.onJobRequested} 와 같은 이유·같은 순서다.
	 *
	 * <p>접수 자체의 중복은 세 겹으로 막힌다: 이 멱등 기록, {@code Idempotency-Key}({@code eventId}),
	 * 그리고 {@code simulation_job_reevaluation_basis_uq} 다. 마지막 겹이 <b>다른 eventId 로
	 * 같은 Twin 버전</b>이 왔을 때의 최종 방어선이며, 완료 Job 재사용으로 수렴한다 (BE-039).
	 */
	public void onTwinUpdated(EventEnvelope envelope, Map<String, Object> payload) {
		if (!envelope.isSupportedBy(MAX_SCHEMA_VERSION)) {
			throw new UnsupportedSchemaVersionException(
					envelope.eventType(), envelope.schemaVersion(), MAX_SCHEMA_VERSION);
		}

		long businessId = envelope.businessId();
		long twinVersion = requiredLong(payload, "twinVersion");
		long updatedStoreId = requiredLong(payload, "storeId");
		String changeReason = payload.get("changeReason") == null
				? null : String.valueOf(payload.get("changeReason"));

		Boolean firstDelivery = transaction.execute(status ->
				guard.claim(envelope, PROCESSOR, PROCESSOR_VERSION, ProcessedEvent.Mode.LIVE));
		if (!Boolean.TRUE.equals(firstDelivery)) {
			log.debug("이미 처리한 Twin 갱신이다 eventId={}", envelope.eventId());
			return;
		}

		Optional<ActivePlan> active = scenarios.findActive(businessId);
		if (active.isEmpty()) {
			// ACTIVE 계획이 없는 것은 정상 상태다 (BR-017 — 사업장당 최대 1개, 0개도 정상).
			// 예외를 던지면 정상 상황이 재시도를 거쳐 DLT 로 간다.
			log.debug("ACTIVE 계획이 없어 자동 재평가를 건너뛴다 businessId={} twinVersion={}",
					businessId, twinVersion);
			return;
		}
		ActivePlan plan = active.get();
		// Twin 버전 번호는 매장마다 독립적이다. 다른 매장의 동일 번호로 계산하면 안 된다.
		if (plan.storeId() != updatedStoreId) {
			return;
		}

		// FR-RES-021 — 이전 Twin 의 대기 Job 은 낡은 기준으로 계산하게 되므로 취소하고
		// 최신 Twin 대기 Job 하나로 수렴시킨다. RUNNING 은 시작 Twin 으로 완료한다 (BR-020).
		//
		// 리뷰 C-1 — @Modifying JPA 쿼리는 활성 트랜잭션을 요구하는데, 이 메서드 자체에는
		// @Transactional 이 없고(멱등 기록만 별도로 감쌌다) Kafka 리스너 경로에도 트랜잭션이
		// 없어 TransactionRequiredException 이 났다. QUEUED 취소 대상이 0건이어도 JPA 는
		// 실행 전에 트랜잭션을 요구하므로 예외가 항상 발생했다 — 취소 대상 유무와 무관하게
		// 모든 이벤트가 여기서 죽었다. 멱등 기록이 먼저 commit 돼 있어 재전달로도 복구되지
		// 않는 유실이었다. 멱등 기록 commit → 그 밖에서 다음 단계라는 순서는 유지하고,
		// 취소만 별도의 짧은 트랜잭션으로 감싼다(최소 변경).
		int superseded = transaction.execute(status ->
				jobs.cancelSupersededAutoReevaluations(businessId, twinVersion, clock.instant()));
		if (superseded > 0) {
			log.info("이전 Twin 의 대기 자동 재평가를 취소했다 businessId={} twinVersion<{} cancelled={}",
					businessId, twinVersion, superseded);
		}

		accept(envelope, businessId, twinVersion, changeReason, plan);
	}

	/**
	 * 접수. <b>{@code Idempotency-Key} 는 Kafka {@code eventId} 를 그대로 쓴다</b> (OQ-048 결정 ④).
	 *
	 * <p>Job 접수 계약은 {@code Idempotency-Key} 를 필수로 요구하는데, 그 계약은 "Gateway 가
	 * 사용자 인증과 Ownership 을 확인" 하는 전제로 쓰였다. Kafka Consumer 경로엔 사용자도 Gateway 도
	 * 없다. {@code eventId} 는 이미 유일하고 재전달돼도 같은 값이라 멱등성이 자연히 성립한다 —
	 * 별도 키 생성 규칙을 만들지 않는다.
	 */
	private void accept(EventEnvelope envelope, long businessId, long twinVersion,
			String changeReason, ActivePlan plan) {

		String eventId = envelope.eventId().toString();
		try {
			IntakeResult result = intake.accept(new IntakeCommand(
					businessId,
					plan.storeId(),
					plan.scenarioId(),
					JobType.REEVALUATION,
					plan.versionNo(),
					twinVersion,
					input(plan, changeReason),
					eventId,
					// Gateway 를 거치지 않아 추적 ID 가 없다. 이벤트 ID 로 대체해 로그 상관관계를
					// 유지한다 (NFR-024).
					"evt:" + eventId,
					SimulationJobIntake.TWIN_UPDATED_TRIGGER));

			log.info("ACTIVE 자동 재평가 접수 businessId={} scenarioId={} twinVersion={} jobId={} reused={}",
					businessId, plan.scenarioId(), twinVersion, result.jobId(), result.reused());
		} catch (BusinessException rejected) {
			// 카드 실행 조건 위반(BE-034) 등 접수 자체가 거부된 경우다. 자동 경로에는 응답을 받을
			// 사용자가 없고 재시도해도 같은 결과이므로, 경고만 남기고 끝낸다 — 예외를 올리면
			// 재시도를 거쳐 DLT 로 가지만 거기서 할 수 있는 일도 없다 (Spec §예외상황 5).
			log.warn("ACTIVE 자동 재평가를 접수하지 못했다 — 계획 입력이 실행 조건을 어긴다 "
					+ "businessId={} scenarioId={} code={}",
					businessId, plan.scenarioId(), rejected.errorCode(), rejected);
		}
	}

	/**
	 * 자동 경로의 계산 입력.
	 *
	 * <p>{@code minimumReserve} 는 계약 §입력 Snapshot 의 "서버 확인 {@code minimumReserveAmount}" 다.
	 * HTTP 경로는 Gateway 가 확인해 넘기지만 여기엔 요청자가 없으므로 저장된
	 * {@code scenario_version.effective_reserve_amount} 를 쓴다.
	 * <b>누락을 0 원으로 보정하지 않는다</b>(계약 §입력 Snapshot) — 값이 없으면 키 자체를 넣지 않고
	 * {@code SimulationInput} 의 기본값 처리에 맡긴다.
	 *
	 * <p>{@code changeReason} 은 계산 인자가 아니라 <b>전달값</b>이다. Consumer 가 받은 값을
	 * {@code SCENARIO_RISK_CHANGED} 까지 그대로 넘겨야 하는데(OQ-048) 그 사이에 Worker 가 있고
	 * 둘을 잇는 통로는 Job 행뿐이다. {@code SimulationInput.parse} 는 모르는 키를 무시하므로
	 * Engine 동작은 바뀌지 않는다. 요청 해시에 섞이지만 REEVALUATION 의 중복 판정은
	 * {@code simulation_job_reevaluation_basis_uq}(시나리오 버전 + Twin 버전 + 엔진 버전)가 하므로
	 * 판정 결과가 달라지지 않는다 — 같은 Twin 버전에 {@code changeReason} 이 둘일 수 없다.
	 */
	private static Map<String, Object> input(ActivePlan plan, String changeReason) {
		Map<String, Object> input = new LinkedHashMap<>();
		if (plan.effectiveReserveAmount() != null) {
			input.put("minimumReserve", plan.effectiveReserveAmount());
		}
		if (changeReason != null) {
			input.put("changeReason", changeReason);
		}
		return input;
	}

	/**
	 * payload 필수 숫자 필드.
	 *
	 * <p>{@link IllegalArgumentException} 은 에러 핸들러가 <b>재시도 없이 DLT</b> 로 보낸다
	 * ({@code KafkaConsumerErrorConfig}). 필드가 빠진 이벤트는 다시 받아도 그대로다.
	 */
	private static long requiredLong(Map<String, Object> payload, String field) {
		Object value = payload.get(field);
		if (!(value instanceof Number number)) {
			throw new IllegalArgumentException(
					"FINANCIAL_TWIN_UPDATED payload 에 " + field + " 가 없거나 숫자가 아니다: " + value);
		}
		return number.longValue();
	}
}
