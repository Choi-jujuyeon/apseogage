package com.ssafy.apseogage.simulation.run.application;

import com.ssafy.apseogage.simulation.card.domain.CardExecutionValidator;
import com.ssafy.apseogage.simulation.card.domain.CardExecutionValidator.InputOrigin;
import com.ssafy.apseogage.simulation.card.domain.CardExecutionValidator.Issue;
import com.ssafy.apseogage.simulation.card.infrastructure.JdbcCardSnapshotRepository;
import com.ssafy.apseogage.simulation.common.api.PublicId;
import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.error.ErrorCode;
import com.ssafy.apseogage.simulation.common.error.ErrorResponse;
import com.ssafy.apseogage.simulation.common.event.Topics;
import com.ssafy.apseogage.simulation.engine.domain.SimulationEngine;
import com.ssafy.apseogage.simulation.outbox.application.OutboxAppender;
import com.ssafy.apseogage.simulation.run.domain.JobIdempotencyKey;
import com.ssafy.apseogage.simulation.run.domain.JobStatus;
import com.ssafy.apseogage.simulation.run.domain.SimulationJob;
import com.ssafy.apseogage.simulation.run.infrastructure.JobIdempotencyKeyRepository;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationJobRepository;
import com.ssafy.apseogage.simulation.scenario.infrastructure.JdbcScenarioVersionRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

/**
 * Simulation Job 영속 접수 (FR-JOB-003, FR-JOB-006, OQ-012, 계약: simulation-job-contract.md).
 *
 * <p><b>접수 성공 = 이 트랜잭션의 commit 이다.</b> Gateway 는 여기(Internal REST)를 호출하고
 * commit 이 확인된 뒤에만 사용자에게 {@code 202} 와 {@code jobId} 를 반환한다.
 *
 * <p>Job(정규화된 입력 포함)과 {@code SIMULATION_JOB_REQUESTED} Outbox 를
 * <b>같은 트랜잭션</b>으로 저장한다. commit 후 Kafka 가 죽어 있어도
 * Job·Outbox 가 남아 Publisher 가 재발행한다 (NFR-016, NFR-020).
 *
 * <p>멱등 판정은 DB 가 한다 (BR-022 — Redis 판정 금지):
 * <ul>
 *   <li>{@code operationScope} 는 서버가 {@code jobType} 에서 결정한다 —
 *       클라이언트 지정 scope·해시를 신뢰하지 않는다
 *   <li>같은 키·같은 요청 해시 → 기존 canonical Job 반환 ({@code reused=true})
 *   <li>같은 키·다른 요청 해시 → {@code 409 IDEMPOTENCY_KEY_REUSED}
 *   <li><b>다른 키·같은 요청 해시</b>이고 그 Job 이 {@code QUEUED}·{@code RUNNING} 이면
 *       새 Job 을 만들지 않고 그 키를 기존 canonical Job 에 매핑해 {@code reused=true} 로 반환
 *   <li>동시 접수 → UNIQUE 충돌을 받은 쪽이 다시 조회해 하나의 Job 으로 수렴
 * </ul>
 *
 * <p><b>키가 다른 중복은 왜 따로 막는가.</b> 실제 중복은 응답이 늦어 사용자가 다시 누르거나,
 * 탭이 두 개거나, 프론트가 재시도하며 새 UUID 를 만들 때 온다. 그때 키는 다르고 본문은 같다.
 * 키만 보면 같은 계산이 두 번 돌고, 사업장당 계산 Job 하나라는 워커 규칙과도 어긋난다.
 * 끝난 Job 은 병합 대상이 아니다 — 같은 계획을 다시 돌리는 것은 정상적인 재실행이다.
 */
@Service
public class SimulationJobIntake {

	private static final Logger log = LoggerFactory.getLogger(SimulationJobIntake.class);

	private final SimulationJobRepository repository;
	private final JobIdempotencyKeyRepository keys;
	private final OutboxAppender outbox;
	private final TransactionTemplate transaction;
	private final ObjectMapper objectMapper;
	private final Clock clock;
	private final JdbcScenarioVersionRepository scenarioVersions;
	private final JdbcCardSnapshotRepository cards;

	public SimulationJobIntake(SimulationJobRepository repository, JobIdempotencyKeyRepository keys,
			OutboxAppender outbox, TransactionTemplate transaction, ObjectMapper objectMapper,
			Clock clock, JdbcScenarioVersionRepository scenarioVersions, JdbcCardSnapshotRepository cards) {
		this.repository = repository;
		this.keys = keys;
		this.outbox = outbox;
		this.transaction = transaction;
		this.objectMapper = objectMapper;
		this.clock = clock;
		this.scenarioVersions = scenarioVersions;
		this.cards = cards;
	}

	/**
	 * Job 을 접수한다.
	 *
	 * <p>{@link TransactionTemplate} 을 쓰는 이유: UNIQUE 충돌(동시 접수 경합)을 잡은 뒤
	 * <b>새 트랜잭션</b>으로 기존 Job 을 다시 조회해야 한다. 충돌이 난 트랜잭션은 이미
	 * abort 상태라 그 안에서는 어떤 쿼리도 실행할 수 없다.
	 */
	public IntakeResult accept(IntakeCommand command) {
		JobType jobType = command.jobType();
		String canonicalInput = canonicalJson(command.input());
		// 추적 ID·인증 토큰은 해시에서 제외한다 (계약 §내부 접수).
		String requestHash = sha256(
				"storeId=" + command.storeId()
						+ "|scenarioId=" + command.scenarioId()
						+ "|scenarioVersion=" + command.scenarioVersion()
						+ "|twinVersion=" + command.twinVersion()
						+ "|jobType=" + jobType.name()
						+ "|input=" + canonicalInput);

		try {
			return transaction.execute(status ->
					tryAccept(command, jobType, canonicalInput, requestHash));
		} catch (DataIntegrityViolationException race) {
			// 같은 키가 동시에 들어왔거나(job_idempotency_key_uq),
			// 키는 다른데 같은 계산이 동시에 들어왔다(simulation_job_active_request_uq).
			// 어느 쪽이든 이긴 쪽이 commit 됐으므로 새 트랜잭션에서 다시 해석한다.
			log.info("동시 접수 경합 — 기존 Job 으로 수렴한다 businessId={} key={}",
					command.businessId(), command.idempotencyKey());
			return transaction.execute(status ->
					resolveExisting(command.businessId(), jobType.operationScope(),
							command.idempotencyKey(), requestHash));
		}
	}

	private IntakeResult tryAccept(IntakeCommand command, JobType jobType,
			String canonicalInput, String requestHash) {

		Optional<SimulationJob> byKey = findByKey(
				command.businessId(), jobType.operationScope(), command.idempotencyKey());
		if (byKey.isPresent()) {
			return asExisting(byKey.get(), requestHash);
		}

		// 키는 처음 보는데 같은 계산이 이미 돌고 있으면 새 Job 을 만들지 않는다.
		// 이 키를 그 Job 에 붙여 두 키 모두 같은 jobId 를 복원하게 한다.
		Optional<SimulationJob> active = repository.findActiveByRequestHash(
				command.businessId(), jobType.operationScope(), requestHash);
		if (active.isPresent()) {
			SimulationJob canonical = active.get();
			mapKeyTo(command, jobType, requestHash, canonical);
			log.info("키가 다른 중복 접수 — 실행 중 Job 으로 병합한다 businessId={} key={} jobId={}",
					command.businessId(), command.idempotencyKey(), canonical.getPublicId());
			return asExisting(canonical, requestHash);
		}

		// BR-020 — 접수 시점에 (businessId, storeId, scenarioPublicId, scenarioVersionNo) 를
		// scenario_version 내부 PK 로 고정한다. 존재하지 않으면 BusinessException.notFound() 가
		// 그대로 전파돼 접수를 거부한다 (규약 §2 — 타 사업장도 같은 404).
		long scenarioVersionId = scenarioVersions.historical(
				command.businessId(), command.storeId(), command.scenarioId(), command.scenarioVersion())
				.versionId();

		// BE-034 §구현범위 1 — 실행 월 미선택 등 입력 형식 위반이 있으면 Job 을 만들지 않고
		// 여기서 거부한다. 기준월은 "오늘"로 고정한다(사용자 결정, 2026-09-14) — Twin 조회 없이
		// 판정 가능한 범위로 좁힌 것이다. 위에서 고정한 scenarioVersionId(=이 Job 이 실행할 바로
		// 그 버전)로 카드를 읽는다 — "current" 포인터가 아니다.
		rejectIfInvalidCardInputs(scenarioVersionId);

		String publicId = PublicId.generate(PublicId.Prefix.JOB).value();
		Instant now = clock.instant();
		SimulationJob job = SimulationJob.queued(
				publicId,
				command.businessId(),
				command.storeId(),
				command.scenarioId(),
				command.scenarioVersion(),
				scenarioVersionId,
				command.twinVersion(),
				SimulationEngine.ENGINE_VERSION,
				command.idempotencyKey(),
				jobType.operationScope(),
				requestHash,
				jobType.name(),
				canonicalInput,
				now,
				now);
		repository.save(job);
		mapKeyTo(command, jobType, requestHash, job);

		appendJobRequestedEvent(job, command.requestId());

		return new IntakeResult(publicId, jobType.name(), JobStatus.QUEUED,
				command.scenarioVersion(), command.twinVersion(), now, false);
	}

	/** 키를 canonical Job 에 매핑한다. 최초 접수와 병합 모두 같은 경로다. */
	private void mapKeyTo(IntakeCommand command, JobType jobType, String requestHash,
			SimulationJob canonical) {
		keys.save(JobIdempotencyKey.of(
				command.businessId(),
				jobType.operationScope(),
				command.idempotencyKey(),
				requestHash,
				canonical.getSimulationJobId(),
				clock.instant()));
	}

	/**
	 * 키 → canonical Job. 매핑 테이블이 정본이다 — 병합된 키는 Job 행의
	 * {@code idempotency_key} 에 없기 때문이다.
	 */
	private Optional<SimulationJob> findByKey(long businessId, String operationScope, String key) {
		return keys.findByBusinessIdAndOperationScopeAndIdempotencyKey(
						businessId, operationScope, key)
				.flatMap(mapping -> repository.findById(mapping.getCanonicalJobId()));
	}

	/**
	 * 카드 실행 조건을 검사하고, 위반이 있으면 Job 을 만들지 않고 거부한다(BE-034 §구현범위 1,
	 * FR-SCN-023, 요구사항 정의서 #work-be-034). {@code baseMonth}는 이 접수 시각의 달로
	 * 고정한다 — 별도 Twin 조회 없이 판정 가능한 범위로 좁힌 결정이다(사용자 결정, 2026-09-14).
	 *
	 * <p>{@code scenarioVersionId}는 위에서 이미 {@code scenarioVersions.historical(...)}로
	 * 고정한, 이 Job 이 실제로 실행할 바로 그 버전이다 — {@code CardValidationService}(current
	 * 포인터 기준)를 그대로 재사용하지 않는다. Job 은 "current" 가 아니라 <b>접수 시점에 고정한
	 * 임의 시나리오 버전</b>으로 실행되므로(BR-020과 같은 원칙), current 만 검사하는 경로를
	 * 쓰면 "current" 포인터가 아직 설정되지 않았거나 다른 버전을 가리키는 정상적인 접수까지
	 * 잘못 거부하게 된다.
	 *
	 * <p>한 요청에 위반이 여러 건이면 카드 순서 → 카드 내부 검사 순서로 <b>첫 번째</b> 것을
	 * 대표 {@code code}로 쓰고, 전체는 {@code details[]}에 담는다 — 같은 입력이면 항상 같은
	 * 코드가 나와야 프론트 분기가 흔들리지 않는다(결정론).
	 *
	 * <p><b>접수 경로 밖에서도 부른다.</b> CARD-06의 동기(200) 경로는 Job 접수를 거치지 않고
	 * 그 자리에서 계산하므로 이 메서드를 직접 부르지 않으면 같은 API가 조합 수에 따라 검증
	 * 여부가 갈린다 — 불완전한 카드가 "현금 부족"으로 잘못 안내되는 원인이 된다(BE-033 검토).
	 * 두 경로가 같은 판정을 쓰도록 공개한다.
	 */
	public void rejectIfInvalidCardInputs(long scenarioVersionId) {
		YearMonth baseMonth = YearMonth.now(clock);
		List<ErrorResponse.FieldError> details = new ArrayList<>();
		ErrorCode leadCode = null;
		for (var card : cards.findAll(scenarioVersionId)) {
			for (Issue issue : CardExecutionValidator.validate(card, baseMonth, InputOrigin.CURRENT)) {
				if (leadCode == null) {
					leadCode = issue.code();
				}
				details.add(new ErrorResponse.FieldError(
						"cards[" + card.cardId() + "]." + issue.field(), issue.code().name(), null));
			}
		}
		if (leadCode != null) {
			throw new BusinessException(leadCode, details);
		}
	}

	/**
	 * 같은 트랜잭션에서 {@code SIMULATION_JOB_REQUESTED} 를 적재한다 (NFR-020).
	 * payload 는 실행에 필요한 참조만 싣는다 — 실행 입력은 Consumer 가 영속 Job 에서 읽는다.
	 * 사용자 재시도 Job 도 같은 경로다 (계약 §JOB-03: "재시도 Job 과 Outbox 도 같은 트랜잭션").
	 */
	void appendJobRequestedEvent(SimulationJob job, String requestId) {
		outbox.append(
				"SIMULATION_JOB",
				job.getPublicId(),
				Topics.SIMULATION_JOB_REQUESTED,
				job.getBusinessId(),
				Map.of(
						"jobId", job.getPublicId(),
						"jobType", job.getJobType(),
						"storeId", job.getStoreId(),
						"requestId", requestId),
				clock.instant());
	}

	/**
	 * 경합에서 진 쪽의 재해석. 두 UNIQUE 중 무엇에 걸렸는지 모르므로 둘 다 본다.
	 *
	 * <p>키 매핑이 있으면 같은 키 경합이고, 없으면 키가 다른 같은 계산이 먼저 들어온 것이다.
	 * 후자는 이 트랜잭션에서 자기 키를 이긴 Job 에 매핑한다.
	 */
	IntakeResult resolveExisting(long businessId, String operationScope,
			String idempotencyKey, String requestHash) {
		Optional<SimulationJob> byKey = findByKey(businessId, operationScope, idempotencyKey);
		if (byKey.isPresent()) {
			return asExisting(byKey.get(), requestHash);
		}

		SimulationJob winner = repository
				.findActiveByRequestHash(businessId, operationScope, requestHash)
				.orElseThrow(() -> new IllegalStateException(
						"UNIQUE 충돌이 났는데 기존 Job 이 없다 — 제약과 조회 범위가 어긋났다"));
		keys.save(JobIdempotencyKey.of(businessId, operationScope, idempotencyKey,
				requestHash, winner.getSimulationJobId(), clock.instant()));
		return asExisting(winner, requestHash);
	}

	private IntakeResult asExisting(SimulationJob existing, String requestHash) {
		// 과거 행(request_hash NULL)은 본문 대조가 불가능하므로 canonical Job 으로 취급한다.
		if (existing.getRequestHash() != null && !existing.getRequestHash().equals(requestHash)) {
			throw new BusinessException(ErrorCode.IDEMPOTENCY_KEY_REUSED);
		}
		return new IntakeResult(existing.getPublicId(), existing.getJobType(),
				existing.getStatus(), existing.getScenarioVersionNo(),
				existing.getTwinVersionNo(), existing.getRequestedAt(), true);
	}

	/**
	 * 계산 입력의 canonical JSON — <b>모든 깊이에서 키를 정렬</b>해 직렬화한다.
	 * 필드 순서 같은 의미 없는 차이가 "다른 요청" 으로 판정되면 안 된다 (FR-JOB-006).
	 */
	String canonicalJson(Map<String, Object> input) {
		return objectMapper.writeValueAsString(sortDeep(input == null ? Map.of() : input));
	}

	private static Object sortDeep(Object value) {
		if (value instanceof Map<?, ?> map) {
			SortedMap<String, Object> sorted = new TreeMap<>();
			map.forEach((k, v) -> sorted.put(String.valueOf(k), sortDeep(v)));
			return sorted;
		}
		if (value instanceof Iterable<?> list) {
			java.util.List<Object> out = new java.util.ArrayList<>();
			list.forEach(v -> out.add(sortDeep(v)));
			return out;
		}
		return value;
	}

	static String sha256(String canonical) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
					.digest(canonical.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 은 모든 JVM 에 있다", e);
		}
	}

	/** 접수 대상 작업 종류. scope 는 서버가 여기서 파생한다 (계약 §내부 접수). */
	public enum JobType {
		SIMULATION, OPTIMIZATION, REEVALUATION;

		public String operationScope() {
			return name();
		}
	}

	/**
	 * 접수 요청 (계약 §내부 접수 Body). {@code requestId} 는 Gateway 가 넘긴 추적 ID 다 (NFR-024).
	 */
	public record IntakeCommand(long businessId, long storeId, String scenarioId,
			JobType jobType, long scenarioVersion, long twinVersion, Map<String, Object> input,
			String idempotencyKey, String requestId) {
	}

	/**
	 * 접수 결과 (계약 §내부 접수 Response).
	 *
	 * <p>Gateway 가 이 값으로 SIM-01 응답 Body 를 구성한다 — 그래서 {@code jobId}·{@code status}
	 * 만으로는 부족하다. {@code reused=true} 면 같은 키의 기존 canonical Job 이다 (재사용 200).
	 */
	public record IntakeResult(String jobId, String type, JobStatus status,
			long scenarioVersion, long twinVersion, Instant acceptedAt, boolean reused) {
	}
}
