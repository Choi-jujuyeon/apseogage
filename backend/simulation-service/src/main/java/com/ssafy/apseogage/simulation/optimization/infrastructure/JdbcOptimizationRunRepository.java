package com.ssafy.apseogage.simulation.optimization.infrastructure;

import com.ssafy.apseogage.simulation.common.api.PublicId;
import com.ssafy.apseogage.simulation.engine.domain.GoalEvaluation;
import com.ssafy.apseogage.simulation.optimization.domain.AutoPlacementSearch;
import com.ssafy.apseogage.simulation.optimization.domain.LexicographicRanking.PlacementAssignment;
import com.ssafy.apseogage.simulation.optimization.domain.OptimizationResultState;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import javax.sql.DataSource;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@link AutoPlacementSearch.Result}를 {@code simulation.optimization_run}·
 * {@code optimization_candidate}에 저장한다(BE-033 Spec §구현범위 8, V15 Migration).
 *
 * <p>이 저장은 완료 시점 <b>한 번</b>만 일어난다 — {@code simulation_job}처럼 진행 중 상태를
 * 여러 번 갱신하지 않는다. 진행 정보는 이미 {@code simulation_job}이 담당한다(JOB-01).
 *
 * <p>{@code perspective}(STABILITY/SCHEDULE/GROWTH 분류)·{@code is_duplicate}(유사 후보 제거)·
 * {@code selection_reason}·{@code score}(단일 스칼라 점수)는 이 저장에서 채우지 않는다 — 사전식
 * 순위는 단일 점수가 아니라 기준 3개의 순서이고, 관점 분류·중복 제거는 BE-035 범위다. 지금은
 * {@code rank_no}만으로 순서를 표현한다.
 */
public class JdbcOptimizationRunRepository {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private final NamedParameterJdbcTemplate jdbc;

	public JdbcOptimizationRunRepository(DataSource dataSource) {
		this.jdbc = new NamedParameterJdbcTemplate(dataSource);
	}

	/**
	 * @param topK 저장할 최대 후보 수. {@code rankedCandidates}가 더 많으면 앞에서부터 자른다
	 * @param reductionRounds AI-003 Track B 축소 라운드 수(0~3). Track A나 축소 미적용은 0.
	 *     {@code retry_no}·{@code reduction_rounds} 두 컬럼에 같은 값을 쓴다(OQ-044 일원화,
	 *     V16 Migration)
	 * @return 이 실행의 {@code public_id}(OPT-02 {@code optimizationId})
	 */
	public String save(
			long simulationJobId,
			long scenarioVersionId,
			long twinVersionId,
			String engineVersion,
			AutoPlacementSearch.Result result,
			Instant createdAt,
			Instant completedAt,
			int topK,
			int reductionRounds,
			GoalEvaluation topCandidateGoal) {
		String runPublicId = PublicId.generate(PublicId.Prefix.OPTIMIZATION_RUN).value();
		// KEEP_RESERVE·MAX_REVENUE 중 이번 실행에서 채워진 쪽만 저장 대상이다 — 정책마다 순위
		// 후보 타입이 다르므로(LexicographicRanking.KeepReserveCandidate/MaxRevenueCandidate)
		// 배정 목록(PlacementAssignment)만 뽑아 공통으로 다룬다.
		List<List<PlacementAssignment>> rankedAssignments = !result.rankedCandidates().isEmpty()
				? result.rankedCandidates().stream().map(c -> c.assignments()).toList()
				: result.rankedMaxRevenueCandidates().stream().map(c -> c.assignments()).toList();
		boolean feasible = !rankedAssignments.isEmpty();

		MapSqlParameterSource runParams = new MapSqlParameterSource()
				.addValue("simulationJobId", simulationJobId)
				.addValue("scenarioVersionId", scenarioVersionId)
				.addValue("twinVersionId", twinVersionId)
				.addValue("status", "SUCCEEDED")
				.addValue("engineVersion", engineVersion)
				.addValue("feasible", feasible)
				.addValue("samplingApplied", false) // Track A/B 모두 전수 탐색 — 샘플링 미적용(BE-033 범위)
				// AI-003 축소 라운드 수. retry_no·reduction_rounds 두 컬럼 모두 같은 값이다
				// (OQ-044 "retryCount는 AI 축소 카운터로 일원화").
				.addValue("retryNo", reductionRounds)
				.addValue("reductionRounds", reductionRounds)
				.addValue("createdAt", offsetDateTime(createdAt))
				.addValue("completedAt", offsetDateTime(completedAt))
				.addValue("publicId", runPublicId)
				.addValue("generatedCandidates", result.generatedCandidates())
				.addValue("evaluatedCandidates", result.evaluatedCandidates())
				.addValue("rejectedByConstraint", result.rejectedByConstraint())
				.addValue("resultState", result.resultState().name())
				.addValue("searchComplete", result.searchComplete())
				.addValue("conflicts", toConflictsJson(result))
				// MVP 제외 확정(OQ-044) — BE-036 폐기로 생산자가 없어 항상 빈 배열이다.
				.addValue("minimumRelaxations", "[]")
				.addValue("goalEvaluation", toGoalEvaluationJson(topCandidateGoal));

		jdbc.update(
				"""
				INSERT INTO simulation.optimization_run
				  (simulation_job_id, scenario_version_id, twin_version_id, status, engine_version,
				   feasible, sampling_applied, retry_no, reduction_rounds, created_at, completed_at, public_id,
				   generated_candidates, evaluated_candidates, rejected_by_constraint,
				   result_state, search_complete, conflicts, minimum_relaxations, goal_evaluation)
				VALUES
				  (:simulationJobId, :scenarioVersionId, :twinVersionId, :status, :engineVersion,
				   :feasible, :samplingApplied, :retryNo, :reductionRounds, :createdAt, :completedAt, :publicId,
				   :generatedCandidates, :evaluatedCandidates, :rejectedByConstraint,
				   :resultState, :searchComplete, CAST(:conflicts AS jsonb), CAST(:minimumRelaxations AS jsonb),
				   CAST(:goalEvaluation AS jsonb))
				""",
				runParams);

		long runId = jdbc.queryForObject(
				"SELECT optimization_run_id FROM simulation.optimization_run WHERE public_id = :publicId",
				Map.of("publicId", runPublicId), Long.class);

		List<List<PlacementAssignment>> toSave = rankedAssignments.size() > topK
				? rankedAssignments.subList(0, topK)
				: rankedAssignments;

		for (int i = 0; i < toSave.size(); i++) {
			List<PlacementAssignment> assignments = toSave.get(i);
			int rankNo = i + 1;
			jdbc.update(
					"""
					INSERT INTO simulation.optimization_candidate
					  (optimization_run_id, candidate_no, modified_conditions, is_duplicate,
					   rank_no, selected, created_at, public_id)
					VALUES
					  (:runId, :candidateNo, CAST(:modifiedConditions AS jsonb), :isDuplicate,
					   :rankNo, :selected, :createdAt, :publicId)
					""",
					new MapSqlParameterSource()
							.addValue("runId", runId)
							.addValue("candidateNo", rankNo)
							.addValue("modifiedConditions", toModifiedConditionsJson(assignments))
							.addValue("isDuplicate", false)
							.addValue("rankNo", rankNo)
							.addValue("selected", rankNo == 1)
							.addValue("createdAt", offsetDateTime(completedAt))
							.addValue("publicId", PublicId.generate(PublicId.Prefix.OPTIMIZATION_CANDIDATE).value()));
		}

		return runPublicId;
	}

	/**
	 * OPT-02 조회 (BE-033, docs/api-spec/endpoints/opt.md §OPT-02). {@code businessId} 는
	 * {@code simulation_job} 을 거쳐 확인한다 — {@code optimization_run} 자체는 사업장을 모른다.
	 * 타 사업장 값은 {@code empty} 를 반환하고 호출자가 404 로 옮긴다(NFR-007).
	 */
	public Optional<PersistedRun> findByPublicId(long businessId, String publicId) {
		PersistedRun run;
		try {
			run = jdbc.queryForObject(
					"""
					SELECT r.public_id, j.scenario_public_id, j.scenario_version_no, j.twin_version_no,
					       r.result_state, r.feasible, r.generated_candidates, r.evaluated_candidates,
					       r.rejected_by_constraint, r.search_complete,
					       r.conflicts::text AS conflicts, r.minimum_relaxations::text AS minimum_relaxations,
					       r.goal_evaluation::text AS goal_evaluation
					FROM simulation.optimization_run r
					JOIN simulation.simulation_job j ON j.simulation_job_id = r.simulation_job_id
					WHERE r.public_id = :publicId AND j.business_id = :businessId
					""",
					new MapSqlParameterSource().addValue("publicId", publicId).addValue("businessId", businessId),
					(rs, rowNum) -> new PersistedRun(
							rs.getString("public_id"),
							rs.getString("scenario_public_id"),
							rs.getLong("scenario_version_no"),
							rs.getLong("twin_version_no"),
							rs.getString("result_state"),
							rs.getBoolean("feasible"),
							rs.getInt("generated_candidates"),
							rs.getInt("evaluated_candidates"),
							rs.getInt("rejected_by_constraint"),
							rs.getObject("search_complete", Boolean.class),
							List.of(),
							readConflicts(rs.getString("conflicts")),
							readRelaxations(rs.getString("minimum_relaxations")),
							readGoalEvaluation(rs.getString("goal_evaluation"))));
		} catch (EmptyResultDataAccessException notFound) {
			return Optional.empty();
		}

		List<PersistedCandidate> candidates = jdbc.query(
				"""
				SELECT oc.public_id, oc.rank_no, oc.selected, oc.modified_conditions::text AS modified_conditions
				FROM simulation.optimization_candidate oc
				JOIN simulation.optimization_run r ON r.optimization_run_id = oc.optimization_run_id
				WHERE r.public_id = :publicId
				ORDER BY oc.rank_no
				""",
				new MapSqlParameterSource().addValue("publicId", publicId),
				(rs, rowNum) -> new PersistedCandidate(
						rs.getString("public_id"), rs.getInt("rank_no"), rs.getBoolean("selected"),
						readModifiedConditions(rs.getString("modified_conditions"))));

		return Optional.of(run.withCandidates(candidates));
	}

	/** JOB-01 {@code resultRef} 조립용 — {@code jobType=OPTIMIZATION} Job 이 성공하면 이 값으로 이어진다. */
	public Optional<String> findPublicIdBySimulationJobId(long simulationJobId) {
		return jdbc.query(
				"SELECT public_id FROM simulation.optimization_run WHERE simulation_job_id = :jobId",
				new MapSqlParameterSource().addValue("jobId", simulationJobId),
				(rs, rowNum) -> rs.getString("public_id"))
				.stream().findFirst();
	}

	private static Map<String, String> readModifiedConditions(String json) {
		if (json == null) {
			return Map.of();
		}
		return JSON.readValue(json, Map.class);
	}

	/** OPT-02 응답 조립에 필요한 최소 필드(BE-035 의 관점·근거·metrics 는 여기 없다 — 그 계층은 미구현). */
	public record PersistedRun(
			String optimizationId,
			String scenarioId,
			long scenarioVersion,
			long twinVersion,
			String resultState,
			boolean feasible,
			int generatedCandidates,
			int evaluatedCandidates,
			int rejectedByConstraint,
			Boolean searchComplete,
			List<PersistedCandidate> candidates,
			List<Conflict> conflicts,
			List<MinimumRelaxation> minimumRelaxations,
			Map<String, Object> goalEvaluation) {

		PersistedRun withCandidates(List<PersistedCandidate> candidates) {
			return new PersistedRun(optimizationId, scenarioId, scenarioVersion, twinVersion, resultState,
					feasible, generatedCandidates, evaluatedCandidates, rejectedByConstraint, searchComplete,
					candidates, conflicts, minimumRelaxations, goalEvaluation);
		}
	}

	/** {@code modifiedConditions} 는 {cardId: "YYYY-MM"} — {@link #toModifiedConditionsJson}의 역직렬화. */
	public record PersistedCandidate(
			String candidateId, int rankNo, boolean selected, Map<String, String> modifiedConditions) {
	}

	/**
	 * {@code resultState=INFEASIBLE}일 때만 1건 채운다(BE-034 §구현범위 5, FR-OPT-010,
	 * docs/api-spec/endpoints/opt.md §유효 후보 없음 예시와 같은 필드 이름). {@code constraints}는
	 * {@link AutoPlacementSearch.Result#lockedCardConstraints()}를 그대로 담은 {@code
	 * "{제약종류}({카드명} {실행월})"} 형식 문자열 목록이다(예: {@code "FIXED_CARD_DATE(직원 채용
	 * 10월)"}).
	 */
	public record Conflict(List<String> constraints, String reason) {
	}

	/**
	 * {@code minimumRelaxations}("뭘 풀면 가능해지는지")는 MVP 제외가 확정됐다(2026-09-14,
	 * OQ-044 — 제한 재탐색을 맡을 BE-036이 폐기되어 생산자가 없다). 이 저장은 항상 빈 배열만
	 * 쓴다. 레코드 타입은 {@code opt.md}가 여전히 배열 필드로 정의하는 응답 계약을 표현하기
	 * 위해 남긴다 — 값을 채우는 계산 로직은 만들지 않는다.
	 */
	public record MinimumRelaxation(String constraint, String suggestedValue, String expectedEffect) {
	}

	/**
	 * 1등 후보의 월별 목표 평가를 저장 모양으로 만든다 (V17, BE-033).
	 *
	 * <p><b>CARD-06 200 응답의 {@code goalEvaluation}과 같은 모양</b>으로 만든다 — OPT-02가 이
	 * JSON을 그대로 돌려주므로 두 응답이 저절로 같아진다. 금액은 {@link Money}를 그대로 싣지 않고
	 * {@code won()}으로 평탄화한다(원 단위 정수, FR-NORM-003). 유효 후보가 없으면 {@code null}이다.
	 */
	private static String toGoalEvaluationJson(GoalEvaluation goal) {
		if (goal == null) {
			return null;
		}
		List<Map<String, Object>> monthly = new ArrayList<>(goal.monthly().size());
		for (GoalEvaluation.MonthlyGoal row : goal.monthly()) {
			Map<String, Object> m = new LinkedHashMap<>();
			m.put("month", row.month().toString());
			m.put("baselineRevenue", row.baselineRevenue() == null ? null : row.baselineRevenue().won());
			m.put("storeReserveWish", row.storeReserveWish().won());
			m.put("targetBalance", row.targetBalance().won());
			m.put("endingBalance", row.endingBalance().won());
			m.put("shortfall", row.shortfall().won());
			monthly.add(m);
		}
		Map<String, Object> json = new LinkedHashMap<>();
		json.put("monthly", monthly);
		json.put("shortfallMonthCount", goal.shortfallMonthCount());
		json.put("totalShortfall", goal.totalShortfall().won());
		json.put("minimumGoalMargin", goal.minimumGoalMargin() == null ? null : goal.minimumGoalMargin().won());
		json.put("totalRevenue", goal.totalRevenue());
		json.put("totalOperatingResult", goal.totalOperatingResult());
		json.put("hardConstraintsSatisfied", goal.hardConstraintsSatisfied());
		json.put("status", goal.status().name());
		json.put("riskResolution", goal.riskResolution());
		json.put("limitations", goal.limitations());
		return JSON.writeValueAsString(json);
	}

	/** 저장한 JSON을 그대로 돌려준다 — 재계산하지 않으므로 CARD-06 200 과 항상 같은 값이다. */
	private static Map<String, Object> readGoalEvaluation(String json) {
		return json == null ? null : JSON.readValue(json, Map.class);
	}

	/** {cardId: "YYYY-MM"} 형태로 이 후보의 배정을 직렬화한다(감사·재현용). */
	private static String toModifiedConditionsJson(List<PlacementAssignment> assignments) {
		Map<String, String> byCard = new TreeMap<>();
		for (PlacementAssignment a : assignments) {
			byCard.put(a.cardId(), a.month().toString());
		}
		return JSON.writeValueAsString(byCard);
	}

	/**
	 * {@code result.resultState() != INFEASIBLE}이면 {@code "[]"}. INFEASIBLE이면 잠금·직접
	 * 선택 카드의 고정 조건 전부를 한 항목의 {@code constraints}로 묶는다 — 이 조합 전체가
	 * 전수 탐색을 통과 못 했다는 뜻이라 여러 조건을 각각 별개 원인으로 분리하지 않는다
	 * (분리하려면 제약을 하나씩 풀며 재탐색해야 하고, 그건 이 계산이 하지 않는다).
	 */
	private static String toConflictsJson(AutoPlacementSearch.Result result) {
		if (result.resultState() != OptimizationResultState.INFEASIBLE
				|| result.lockedCardConstraints().isEmpty()) {
			return "[]";
		}
		var conflict = new Conflict(result.lockedCardConstraints(),
				"조합 " + result.generatedCandidates() + "개를 모두 검토했지만 이 조건들을 만족하는 배치가 없습니다.");
		return JSON.writeValueAsString(List.of(conflict));
	}

	private static List<Conflict> readConflicts(String json) {
		if (json == null) {
			return List.of();
		}
		return JSON.readValue(json, JSON.getTypeFactory().constructCollectionType(List.class, Conflict.class));
	}

	private static List<MinimumRelaxation> readRelaxations(String json) {
		if (json == null) {
			return List.of();
		}
		return JSON.readValue(json,
				JSON.getTypeFactory().constructCollectionType(List.class, MinimumRelaxation.class));
	}

	private static OffsetDateTime offsetDateTime(Instant instant) {
		return instant.atOffset(ZoneOffset.UTC);
	}
}
