package com.ssafy.apseogage.simulation.optimization.application;

import com.ssafy.apseogage.simulation.card.domain.CardSnapshot;
import com.ssafy.apseogage.simulation.card.infrastructure.JdbcCardSnapshotRepository;
import com.ssafy.apseogage.simulation.common.api.PublicId;
import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.error.ErrorCode;
import com.ssafy.apseogage.simulation.common.error.ErrorResponse;
import com.ssafy.apseogage.simulation.engine.application.TwinSnapshotPort;
import com.ssafy.apseogage.simulation.engine.domain.CashflowEntry;
import com.ssafy.apseogage.simulation.engine.domain.GoalEvaluation;
import com.ssafy.apseogage.simulation.engine.domain.Money;
import com.ssafy.apseogage.simulation.engine.domain.MonthlyGoals;
import com.ssafy.apseogage.simulation.engine.domain.MonthlyProjection;
import com.ssafy.apseogage.simulation.engine.domain.MonthlyProjectionInput;
import com.ssafy.apseogage.simulation.engine.domain.OperatingPolicy;
import com.ssafy.apseogage.simulation.engine.domain.SimulationEngine;
import com.ssafy.apseogage.simulation.optimization.domain.AutoPlacementSearch;
import com.ssafy.apseogage.simulation.optimization.domain.CandidateEvaluator.ResolvedCard;
import com.ssafy.apseogage.simulation.optimization.domain.CardEffectExpander;
import com.ssafy.apseogage.simulation.optimization.domain.LexicographicRanking.PlacementAssignment;
import com.ssafy.apseogage.simulation.optimization.domain.OptimizationResultState;
import com.ssafy.apseogage.simulation.optimization.domain.PlacementSchedule;
import com.ssafy.apseogage.simulation.optimization.infrastructure.JdbcOptimizationRunRepository;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.IntakeCommand;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.IntakeResult;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.JobType;
import com.ssafy.apseogage.simulation.run.domain.JobStatus;
import com.ssafy.apseogage.simulation.run.domain.SimulationJob;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationJobRepository;
import com.ssafy.apseogage.simulation.scenario.infrastructure.JdbcScenarioVersionRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * CARD-06 (운영 유형 적용·자동 배치) 실행 — 동기(Track A) / 비동기(Track B) 하이브리드
 * (BE-033 Spec 2026-09-14-be033-auto-placement-candidate-search §구현범위 1).
 *
 * <p>{@code N}(탐색공간 크기)을 카드 스냅샷만으로 값싸게 계산해 경로를 정한다 —
 * 이 계산은 Twin 조회·Engine 실행이 필요 없다({@link AutoPlacementSearch#searchSpaceSize}).
 *
 * <p>Track A 는 {@link OptimizationJobExecutor}·{@link AutoPlacementSearch}(전수 탐색이 이미 있는 것)를
 * 그대로 재사용하고, {@code simulation_job}을 <b>이 요청 스레드가 스스로 워커 역할을 맡아</b>
 * QUEUED→RUNNING→SUCCEEDED로 전이시킨 뒤 {@code optimization_run}·{@code optimization_candidate}를
 * 저장한다 — Track B(Worker)와 같은 감사 기록 모양을 남기기 위해서다(Spec §구현범위 8). 새 상태
 * 전이 경로를 만들지 않고 {@link SimulationJobRepository}의 기존 조건부 UPDATE를 그대로 쓴다.
 *
 * <p>Track B는 {@link SimulationJobIntake#accept}를 그대로 호출한다 — 접수·멱등성·Outbox는
 * 이미 완성된 계약이라 이 클래스가 새로 만들지 않는다.
 */
@Service
public class OperatingProfileService {

	/** BE-033 Spec §5 확정값(2026-09-14, 사용자 결정). */
	private static final BigDecimal DEFAULT_TOLERANCE = new BigDecimal("0.05");
	/** BE-033 Spec §메모리 K=20 확정(2026-09-14, 사용자 결정) — {@link JdbcOptimizationRunRepository#save}의 topK. */
	private static final int CANDIDATE_STORAGE_LIMIT = 20;
	private static final String TRACK_A_WORKER_ID = "card-06-sync";

	private final JdbcScenarioVersionRepository versions;
	private final DataSource dataSource;
	private final TwinSnapshotPort twins;
	private final SimulationJobRepository jobs;
	private final SimulationJobIntake intake;
	private final TransactionTemplate tx;
	private final Clock clock;
	private final long nTarget;
	private final long nHardLimit;
	private final long syncTimeoutSeconds;

	public OperatingProfileService(
			JdbcScenarioVersionRepository versions,
			DataSource dataSource,
			TwinSnapshotPort twins,
			SimulationJobRepository jobs,
			SimulationJobIntake intake,
			TransactionTemplate tx,
			Clock clock,
			@Value("${apseogage.optimization.n-target:200}") long nTarget,
			@Value("${apseogage.optimization.n-hard-limit:1000000}") long nHardLimit,
			@Value("${apseogage.optimization.sync-timeout-seconds:10}") long syncTimeoutSeconds) {
		this.versions = versions;
		this.dataSource = dataSource;
		this.twins = twins;
		this.jobs = jobs;
		this.intake = intake;
		this.tx = tx;
		this.clock = clock;
		this.nTarget = nTarget;
		this.nHardLimit = nHardLimit;
		this.syncTimeoutSeconds = syncTimeoutSeconds;
	}

	/**
	 * @param businessId 권한 경계
	 * @param storeId 분석 단위
	 * @param scenarioId 대상 시나리오
	 * @param policy 요청 본문의 운영 유형 정책 — CARD-07 승인 전이라 {@code scenario_version}에서
	 *     읽지 않는다(BE-032 승인 전 값은 요청이 정본이다)
	 * @param autoPlace {@code false}면 탐색 없이 현재 배치 그대로 평가만 한다
	 * @param expectedScenarioVersion 낙관적 잠금 기준 버전
	 * @param expectedTwinVersion 이 요청이 고정할 Twin 버전 — 서버가 "최신"을 해석하지 않는다(BR-020)
	 * @param idempotencyKey Track B(202) 접수에만 쓰인다. Track A는 매번 새로 계산한다(멱등 저장 없음)
	 */
	public record Command(
			long businessId, long storeId, String scenarioId, OperatingPolicy policy, boolean autoPlace,
			long expectedScenarioVersion, long expectedTwinVersion, String idempotencyKey, String requestId,
			Long requestedByUserId) {
		public Command(long businessId, long storeId, String scenarioId, OperatingPolicy policy, boolean autoPlace,
				long expectedScenarioVersion, long expectedTwinVersion, String idempotencyKey, String requestId) {
			this(businessId, storeId, scenarioId, policy, autoPlace, expectedScenarioVersion,
					expectedTwinVersion, idempotencyKey, requestId, null);
		}
	}

	/** 응답 판별 — Track A(동기)는 {@code body}, Track B(비동기)는 {@code accepted}만 채운다. */
	public record Outcome(SyncBody body, AcceptedJob accepted) {

		public boolean isAsync() {
			return accepted != null;
		}
	}

	public record AcceptedJob(String jobId, String type, String status, boolean reused) {
	}

	public record SyncBody(
			String resultKind,
			OperatingPolicy operatingPolicy,
			Source source,
			List<Placement> placements,
			GoalEvaluation goalEvaluation,
			SearchEvidence searchEvidence,
			long scenarioVersion,
			String optimizationId) {
	}

	public record Source(long scenarioVersion, long twinVersion, String engineVersion, String policyVersion) {
	}

	public record Placement(String cardId, List<YearMonth> executionMonths, int runDurationMonths, String reason) {
	}

	public record SearchEvidence(
			int generatedCandidates, int evaluatedCandidates, int rejectedByConstraint, int retryCount,
			boolean searchComplete, String selectionBasis, String resultState, int reductionRounds) {
	}

	public Outcome evaluate(Command command) {
		Objects.requireNonNull(command, "command");

		JdbcScenarioVersionRepository.Version version = versions.current(
				command.businessId(), command.storeId(), command.scenarioId(), false);
		if (version.versionNo() != command.expectedScenarioVersion()) {
			throw new BusinessException(ErrorCode.VERSION_CONFLICT);
		}

		// BE-034 가 접수 경로에 만든 카드 입력 검증을 동기 경로도 탄다. 이걸 건너뛰면 같은
		// CARD-06 이 조합 수에 따라 다르게 동작한다 — 비동기는 422 INCOMPLETE_CARD_EXISTS("필수값이
		// 없다")인데 동기는 그 카드가 전개 실패로 빠져 422 NO_VALID_PLACEMENT("현금이 부족하다")가
		// 된다. 사용자가 빈 입력란 대신 금액·기간을 고치러 가게 만드는 잘못된 안내다.
		intake.rejectIfInvalidCardInputs(version.versionId());

		List<CardSnapshot> cards = new JdbcCardSnapshotRepository(dataSource).findAll(version.versionId())
				.stream().filter(CardSnapshot::eligibleForOptimization).toList();

		if (!command.autoPlace()) {
			return new Outcome(evaluateWithoutSearch(command, version, cards), null);
		}

		Map<String, List<YearMonth>> searchSpace = collectAllowedMonths(cards);
		if (searchSpace.isEmpty()) {
			throw new BusinessException(ErrorCode.NO_SEARCHABLE_VARIABLE);
		}
		long n = searchSpaceSizeWithinLimit(searchSpace);

		if (n <= nTarget) {
			return new Outcome(runTrackA(command, version, cards), null);
		}
		return new Outcome(null, acceptTrackB(command, version));
	}

	/**
	 * 탐색공간 크기를 구하되 <b>상한을 넘으면 접수 자체를 거부한다</b>(422
	 * {@code SEARCH_SPACE_TOO_LARGE}, card.md CARD-06 §3, FR-OPT-003).
	 *
	 * <p>여기 상한은 {@code N_TARGET}(Track A/B 분기선)이 아니라 <b>AI-003 축소를 시도할 가치조차
	 * 없는 크기</b>의 방어선이다. 이게 없으면 카드 20장 × 허용월 12개 같은 입력이
	 * {@code Math.multiplyExact} 오버플로로 {@code 500}이 되거나, 끝나지 않을 Job이 접수된다.
	 *
	 * <p>계약의 {@code SEARCH_SPACE_TOO_LARGE}는 원래 "축소 <b>후에도</b> 상한 초과"를 가리킨다
	 * (Track B Worker 시점). 같은 코드를 접수 시점 방어선으로도 쓰되 {@code details}의 사유로
	 * 둘을 구분한다 — 계약 문구 자체는 바꾸지 않는다(명세 책임자 합의 사항).
	 */
	private long searchSpaceSizeWithinLimit(Map<String, List<YearMonth>> searchSpace) {
		long n;
		try {
			n = AutoPlacementSearch.searchSpaceSize(searchSpace);
		} catch (ArithmeticException overflow) {
			// long 으로도 셀 수 없다 — 상한 비교조차 의미가 없으므로 곧바로 거부한다.
			throw tooLarge(searchSpace, null);
		}
		if (n > nHardLimit) {
			throw tooLarge(searchSpace, n);
		}
		return n;
	}

	/** {@code details}에 조합 수와 "허용월이 가장 많은 카드"를 담는다 — 무엇을 줄여야 하는지 알려준다. */
	private BusinessException tooLarge(Map<String, List<YearMonth>> searchSpace, Long n) {
		List<ErrorResponse.FieldError> details = new ArrayList<>();
		details.add(new ErrorResponse.FieldError("searchSpace.combinations",
				n == null ? "OVERFLOW" : String.valueOf(n), String.valueOf(nHardLimit)));
		searchSpace.entrySet().stream()
				.sorted(Map.Entry.<String, List<YearMonth>>comparingByValue(
								Comparator.comparingInt(List::size)).reversed()
						.thenComparing(Map.Entry.comparingByKey()))
				.limit(3)
				.forEach(e -> details.add(new ErrorResponse.FieldError(
						"cards[" + e.getKey() + "].allowedMonths", "REDUCE_ALLOWED_MONTHS",
						String.valueOf(e.getValue().size()))));
		return new BusinessException(ErrorCode.SEARCH_SPACE_TOO_LARGE, details);
	}

	/** {@code autoPlace=false} — 탐색 없이 현재 저장된 실행 월 그대로 평가한다(card.md CARD-06 §1). */
	private SyncBody evaluateWithoutSearch(
			Command command, JdbcScenarioVersionRepository.Version version, List<CardSnapshot> cards) {

		TwinSnapshotPort.ProjectionInputs projections = twins.fetchProjectionInputs(
				command.businessId(), command.storeId(), command.expectedTwinVersion(), Money.ZERO,
				command.requestId(), command.requestedByUserId());

		List<ResolvedCard> resolved = new ArrayList<>();
		for (CardSnapshot card : cards) {
			List<YearMonth> months = card.executionMonths().stream()
					.map(CardSnapshot.ExecutionMonth::month).distinct().sorted().toList();
			if (!months.isEmpty()) {
				resolved.add(new ResolvedCard(card.cardId(), card.title(), card.effects(), months));
			}
		}

		// Use the version's frozen denominators; incomplete denominators stay unavailable.
		GoalEvaluation goalEvaluation = OptimizationJobExecutor.evaluatePlacement(
				resolved, projections.monthly(), command.policy(),
				projections.baselineRevenue(), projections.baselineOperatingExpense());

		List<Placement> placements = cards.stream()
				.filter(c -> "AUTO_PLACED".equals(c.scheduleMode()))
				.map(c -> new Placement(
						c.cardId(),
						c.executionMonths().stream().map(CardSnapshot.ExecutionMonth::month).distinct().sorted().toList(),
						c.runDurationMonths() == null ? 1 : c.runDurationMonths(),
						"탐색 없이 현재 배치를 그대로 평가함(autoPlace=false)"))
				.toList();

		SearchEvidence evidence = new SearchEvidence(1, 1, 0, 0, true,
				command.policy().profileType().name(), OptimizationResultState.OPTIMAL.name(), 0);

		return new SyncBody("PREVIEW", command.policy(),
				new Source(version.versionNo(), command.expectedTwinVersion(), SimulationEngine.ENGINE_VERSION,
						command.policy().policyVersion()),
				placements, goalEvaluation, evidence, version.versionNo(), null);
	}

	/** {@code N <= N_TARGET} — 그 자리에서 전수 탐색한다(card.md CARD-06 §2). */
	private SyncBody runTrackA(Command command, JdbcScenarioVersionRepository.Version version, List<CardSnapshot> cards) {
		TwinSnapshotPort.ProjectionInputs projections = twins.fetchProjectionInputs(
				command.businessId(), command.storeId(), command.expectedTwinVersion(), Money.ZERO,
				command.requestId(), command.requestedByUserId());

		// 비동기(Job)의 60초와 다른 값이다 — 여기는 사장님이 화면 앞에서 기다리는 경로이고,
		// 취소 버튼을 달 수 없다(응답이 오기 전에는 클라이언트에 jobId 가 없다). "취소하지 못한 채
		// 묶여 있는 시간"을 짧게 유지하는 것이 이 값의 목적이다(2026-09-14 사용자 결정).
		// 애초에 이 경로는 N<=nTarget 만 오므로 이 예산으로 충분하다 — 넘치면 비동기로 가라는 신호다.
		Instant deadline = clock.instant().plusSeconds(syncTimeoutSeconds);
		AutoPlacementSearch.Result result;
		try {
			result = OptimizationJobExecutor.run(
					cards, projections.monthly(), command.policy(),
					projections.baselineRevenue(), projections.baselineOperatingExpense(),
					DEFAULT_TOLERANCE, deadline, clock);
		} catch (OptimizationJobExecutor.NoSearchableVariableException e) {
			throw new BusinessException(ErrorCode.NO_SEARCHABLE_VARIABLE);
		}

		boolean keepReserve = command.policy().profileType() == OperatingPolicy.ProfileType.KEEP_RESERVE;
		List<PlacementAssignment> winningAssignments = keepReserve
				? firstAssignments(result.rankedCandidates(), c -> c.assignments())
				: firstAssignments(result.rankedMaxRevenueCandidates(), c -> c.assignments());

		// 후보가 없으면 null 이다. 그래도 저장은 먼저 한다 — 422 로 끝나는 실행도 감사 기록은 남는다.
		// Winner evaluation uses the identical Snapshot values supplied to search.
		GoalEvaluation goalEvaluation = OptimizationJobExecutor.evaluateWinner(
				cards, winningAssignments, projections.monthly(), command.policy(),
				projections.baselineRevenue(), projections.baselineOperatingExpense());

		String publicId = persistTrackA(command, version, projections, cards, result, goalEvaluation);

		if (winningAssignments == null) {
			// 동기 경로는 422 다(card.md CARD-06 §3). 원인이 둘이라 문구를 나눈다: 전수 탐색을
			// 끝내고도 없었으면 "불가능", 예산이 모자라 못 봤으면 "시간 안에 못 찾음"이다.
			throw result.searchComplete()
					? new BusinessException(ErrorCode.NO_VALID_PLACEMENT)
					: new BusinessException(ErrorCode.NO_VALID_PLACEMENT,
							"시간 안에 조건을 만족하는 배치를 찾지 못했습니다. 허용 월이나 카드 수를 줄여 주세요.");
		}

		Map<String, CardSnapshot> cardsById = cards.stream().collect(java.util.stream.Collectors.toMap(CardSnapshot::cardId, c -> c));
		List<Placement> placements = winningAssignments.stream()
				.map(a -> new Placement(a.cardId(), PlacementSchedule.at(cardsById.get(a.cardId()), a.month()),
						cardsById.get(a.cardId()).runDurationMonths() == null ? 1 : cardsById.get(a.cardId()).runDurationMonths(),
						keepReserve
								? "목표 미달 합계·미달 월 수·현금 여유 순으로 최상위(KEEP_RESERVE)"
								: "계획 매출·운영손익·현금 여유 순으로 최상위(MAX_REVENUE)"))
				.toList();

		SearchEvidence evidence = new SearchEvidence(
				result.generatedCandidates(), result.evaluatedCandidates(), result.rejectedByConstraint(), 0,
				result.searchComplete(), command.policy().profileType().name(), result.resultState().name(), 0);

		return new SyncBody("PREVIEW", command.policy(),
				new Source(version.versionNo(), command.expectedTwinVersion(), SimulationEngine.ENGINE_VERSION,
						command.policy().policyVersion()),
				placements, goalEvaluation, evidence, version.versionNo(), publicId);
	}

	/**
	 * Track A 감사 저장 — 이 요청 스레드가 스스로 워커 역할을 맡아 {@code simulation_job}을
	 * QUEUED→RUNNING→SUCCEEDED 로 전이시킨다({@link SimulationJobRepository}의 기존 조건부 UPDATE
	 * 그대로 재사용, 새 전이 경로 없음). Track B(Worker)와 같은 모양의 감사 기록을 남기기 위해서다
	 * (Spec §구현범위 8, §핵심설계 트랜잭션 경계 — "Track A: 한 @Transactional로 commit한 뒤 200").
	 *
	 * <p><b>선점 실패는 정상 경합이다.</b> {@code claimForRun}에는 "사업장당 RUNNING 하나"
	 * (INF-004) 조건이 들어 있어, 같은 사업장에서 다른 계산이 실행 중이면 0을 돌려준다 — 있을 수
	 * 없는 상태가 아니라 <b>흔한 상태</b>다. {@code 500}이 아니라 {@code 409}로 알린다. 이때 던지는
	 * 예외가 이 트랜잭션을 롤백해 방금 만든 {@code QUEUED} Job 행도 함께 사라진다 — 남겨 두면
	 * Worker가 나중에 주워 같은 탐색을 한 번 더 돌린다.
	 *
	 * <p><b>알려진 한계</b>: 이 메서드가 Job을 {@code RUNNING}으로 잡고 있는 동안(동기 탐색 최대
	 * 60초) 같은 사업장의 다른 Job은 워커가 선점하지 못한다. 동기 예산 축소(NFR-013은 10초 목표)와
	 * 함께 다룰 후속 과제다 — 이번 수정 범위가 아니다.
	 */
	private String persistTrackA(Command command, JdbcScenarioVersionRepository.Version version,
			TwinSnapshotPort.ProjectionInputs projections, List<CardSnapshot> cards,
			AutoPlacementSearch.Result result, GoalEvaluation goalEvaluation) {
		Instant startedAt = clock.instant();
		return tx.execute(status -> {
			String jobPublicId = PublicId.generate(PublicId.Prefix.JOB).value();
			SimulationJob job = SimulationJob.queued(
					jobPublicId, command.businessId(), command.storeId(), command.scenarioId(),
					command.expectedScenarioVersion(), version.versionId(), command.expectedTwinVersion(),
					SimulationEngine.ENGINE_VERSION, null, JobType.OPTIMIZATION.operationScope(), null,
					JobType.OPTIMIZATION.name(), tools.jackson.databind.json.JsonMapper.builder().build()
							.writeValueAsString(optimizationInput(command)), "USER_REQUESTED", startedAt, startedAt,
					command.requestedByUserId());
			jobs.save(job);
			int claimed = jobs.claimForRun(jobPublicId, TRACK_A_WORKER_ID, startedAt.plusSeconds(60), startedAt);
			if (claimed == 0) {
				// 같은 사업장에 RUNNING Job 이 있다(INF-004 "사업장당 하나"). 코드는 계약이 정한
				// OPTIMIZATION_ALREADY_RUNNING 을 쓰되, 실행 중인 것이 탐색이 아닐 수도 있으므로
				// 문구는 사실대로 적는다.
				throw new BusinessException(ErrorCode.OPTIMIZATION_ALREADY_RUNNING,
						"이 매장에서 다른 계산이 진행 중입니다. 끝난 뒤 다시 시도해 주세요.");
			}

			Instant completedAt = clock.instant();
			// Candidate persistence reevaluates each selected placement using the same frozen inputs.
			// This synchronous work remains part of Track A's response latency.
			List<AutoPlacementSearch.PersistableCandidate> persistable = OptimizationJobExecutor
					.selectForPersistence(cards, result, projections.monthly(), command.policy(),
							projections.baselineRevenue(), projections.baselineOperatingExpense());
			String optimizationPublicId = new JdbcOptimizationRunRepository(dataSource).save(
					job.getSimulationJobId(), version.versionId(), projections.twinVersionId(),
					SimulationEngine.ENGINE_VERSION, result, startedAt, completedAt, CANDIDATE_STORAGE_LIMIT,
					0, // Track A(동기)는 AI-003을 호출하지 않는다 — N<=nTarget이 보장돼 있다
					goalEvaluation, persistable, projections.monthly().baseMonth());

			int completed = jobs.completeSuccess(jobPublicId, TRACK_A_WORKER_ID, 1, completedAt);
			if (completed == 0) {
				throw new IllegalStateException("Track A 감사 Job 완료 확정 실패 — 있을 수 없는 경합");
			}
			return optimizationPublicId;
		});
	}

	/** Track B — 접수만 하고 즉시 반환한다. 실제 축소·탐색·저장은 {@code SimulationJobWorker}가 한다. */
	private AcceptedJob acceptTrackB(Command command, JdbcScenarioVersionRepository.Version version) {
		Map<String, Object> input = optimizationInput(command);
		IntakeResult result = intake.accept(new IntakeCommand(
				command.businessId(), command.storeId(), command.scenarioId(), JobType.OPTIMIZATION,
				command.expectedScenarioVersion(), command.expectedTwinVersion(), input,
				command.idempotencyKey(), command.requestId(),
				// trigger 는 REEVALUATION 전용 검증이라 OPTIMIZATION 은 null 이다 (BE-039 §구현범위 8).
				null, command.requestedByUserId()));
		return new AcceptedJob(result.jobId(), result.type(),
				result.status() == JobStatus.QUEUED ? "QUEUED" : result.status().name(), result.reused());
	}

	private static Map<String, Object> optimizationInput(Command command) {
		return Map.of("minimumReserve", 0L, "tolerance", DEFAULT_TOLERANCE,
				"operatingPolicy", tools.jackson.databind.json.JsonMapper.builder().build()
						.readValue(command.policy().toJson(), Map.class), "placementScheduleVersion", 1);
	}

	/** 1등 후보의 배정. 후보가 없으면 {@code null} — 호출자가 422 로 옮긴다. */
	private static <T> List<PlacementAssignment> firstAssignments(
			List<T> ranked, java.util.function.Function<T, List<PlacementAssignment>> assignments) {
		return ranked.isEmpty() ? null : assignments.apply(ranked.get(0));
	}

	/** {@code AUTO_PLACED} 카드의 허용월 — N 계산 전용이라 순위(rank)는 필요 없다. */
	private static Map<String, List<YearMonth>> collectAllowedMonths(List<CardSnapshot> cards) {
		Map<String, List<YearMonth>> byCard = new LinkedHashMap<>();
		for (CardSnapshot card : cards) {
			if (!"AUTO_PLACED".equals(card.scheduleMode()) || card.locked()) {
				continue;
			}
			List<YearMonth> allowed = card.allowedMonths().stream()
					.map(CardSnapshot.AllowedMonth::month).distinct().sorted().toList();
			if (!allowed.isEmpty()) {
				byCard.put(card.cardId(), allowed);
			}
		}
		return byCard;
	}

}
