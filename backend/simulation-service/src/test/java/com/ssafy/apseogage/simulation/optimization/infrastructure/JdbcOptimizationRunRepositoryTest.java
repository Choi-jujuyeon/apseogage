package com.ssafy.apseogage.simulation.optimization.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.simulation.engine.domain.GoalEvaluation;
import com.ssafy.apseogage.simulation.engine.domain.Money;
import com.ssafy.apseogage.simulation.optimization.domain.AutoPlacementSearch;
import com.ssafy.apseogage.simulation.optimization.domain.LexicographicRanking.KeepReserveCandidate;
import com.ssafy.apseogage.simulation.optimization.domain.LexicographicRanking.PlacementAssignment;
import com.ssafy.apseogage.simulation.optimization.domain.OptimizationResultState;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** {@link JdbcOptimizationRunRepository} — optimization_run·candidate 저장 (BE-033 Spec §구현범위 8). */
@Testcontainers
class JdbcOptimizationRunRepositoryTest {

	@Container
	static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17.11")
			.withDatabaseName("optimization_run_repository_test")
			.withInitScript("db/init-test-schema.sql");

	private JdbcTemplate jdbc;
	private JdbcOptimizationRunRepository repository;
	private long simulationJobId;
	private long scenarioVersionId;

	@BeforeEach
	void migrateAndSeedParents() {
		var dataSource = new DriverManagerDataSource(
				POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
		Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
				.schemas("simulation").defaultSchema("simulation")
				.table("flyway_schema_history_simulation")
				.locations("classpath:db/migration")
				.cleanDisabled(false)
				.load()
				.migrate();
		jdbc = new JdbcTemplate(dataSource);
		jdbc.execute("TRUNCATE simulation.optimization_candidate, simulation.optimization_run, "
				+ "simulation.simulation_job, simulation.scenario_version, simulation.scenario CASCADE");

		jdbc.update("""
				INSERT INTO simulation.scenario
				  (scenario_id, business_id, store_id, created_by_user_id, name, status, created_at, updated_at, public_id)
				VALUES (1, 77, 42, 7, 'test scenario', 'SAVED', now(), now(), 'scn_test')
				""");
		jdbc.update("""
				INSERT INTO simulation.scenario_version
				  (scenario_version_id, scenario_id, base_twin_version_id, version_no, created_at, created_by_user_id)
				VALUES (1, 1, 14, 1, now(), 7)
				""");
		scenarioVersionId = 1L;
		jdbc.update("""
				INSERT INTO simulation.simulation_job
				  (simulation_job_id, business_id, store_id, scenario_version_id, job_type, trigger_type, status,
				   progress_percent, retry_count, max_retries, requested_at, created_at, updated_at,
				   generated_candidate_count, evaluated_candidate_count, valid_candidate_count, public_id,
				   twin_version_no, operation_scope, scenario_public_id, scenario_version_no)
				VALUES (1, 77, 42, 1, 'OPTIMIZATION', 'USER_REQUESTED', 'RUNNING',
				        0, 0, 3, now(), now(), now(), 0, 0, 0, 'job_test1', 999, 'OPTIMIZATION',
				        'scn_test', 1)
				""");
		simulationJobId = 1L;

		repository = new JdbcOptimizationRunRepository(dataSource);
	}

	private static PlacementAssignment assignment(String cardId, int month) {
		return new PlacementAssignment(cardId, YearMonth.of(2026, month));
	}

	/**
	 * BE-035 — 이 파일의 기존 테스트는 저장 메커니즘(순위·topK·conflicts)만 검증하므로
	 * {@code goalEvaluation=null}로 둔다(SimulationResult 미생성). 선정·중복·근거 조립 자체는
	 * {@code OptimizationJobExecutorTest}가 검증한다.
	 */
	private static List<AutoPlacementSearch.PersistableCandidate> asPersistable(
			List<KeepReserveCandidate> candidates) {
		List<AutoPlacementSearch.PersistableCandidate> rows = new java.util.ArrayList<>();
		for (int i = 0; i < candidates.size(); i++) {
			var c = candidates.get(i);
			rows.add(new AutoPlacementSearch.PersistableCandidate(
					c.candidateId(), "KEEP_RESERVE", i + 1, false, i == 0, false, "test reason",
					c.assignments(), null));
		}
		return rows;
	}

	@Test
	void savesRunAndRankedCandidatesWithCorrectOrder() {
		var candidates = List.of(
				new KeepReserveCandidate("c1", Money.of(100_000L), 1, Money.of(500_000L),
						List.of(assignment("card_a", 10))),
				new KeepReserveCandidate("c2", Money.of(50_000L), 0, Money.of(900_000L),
						List.of(assignment("card_a", 11))));
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.OPTIMAL, 5, 5, 0, candidates, List.of(), true, List.of());

		String publicId = repository.save(
				simulationJobId, scenarioVersionId, 999L, "1.0.0", result,
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, null,
				asPersistable(candidates), YearMonth.of(2026, 9));

		assertThat(publicId).startsWith("opt_");

		Map<String, Object> run = jdbc.queryForMap(
				"SELECT * FROM simulation.optimization_run WHERE public_id = ?", publicId);
		assertThat(run.get("result_state")).isEqualTo("OPTIMAL");
		assertThat(run.get("feasible")).isEqualTo(true);
		assertThat(run.get("generated_candidates")).isEqualTo(5);
		assertThat(run.get("evaluated_candidates")).isEqualTo(5);
		assertThat(run.get("rejected_by_constraint")).isEqualTo(0);
		assertThat(run.get("search_complete")).isEqualTo(true);
		assertThat(run.get("simulation_job_id")).isEqualTo(simulationJobId);

		List<Map<String, Object>> savedCandidates = jdbc.queryForList("""
				SELECT oc.rank_no, oc.selected, oc.modified_conditions
				FROM simulation.optimization_candidate oc
				JOIN simulation.optimization_run r ON r.optimization_run_id = oc.optimization_run_id
				WHERE r.public_id = ?
				ORDER BY oc.rank_no
				""", publicId);

		assertThat(savedCandidates).hasSize(2);
		assertThat(savedCandidates.get(0).get("rank_no")).isEqualTo(1);
		assertThat(savedCandidates.get(0).get("selected")).isEqualTo(true);
		assertThat(savedCandidates.get(0).get("modified_conditions").toString()).contains("card_a").contains("2026-10");
		assertThat(savedCandidates.get(1).get("rank_no")).isEqualTo(2);
		assertThat(savedCandidates.get(1).get("selected")).isEqualTo(false);
	}

	@Test
	void savesReductionRoundsToRetryNoAndReductionRoundsColumns() {
		// AI-003, Spec 2026-09-14-ai003-track-b-search-reduction — OQ-044로 retryCount는 AI 축소
		// 카운터로 일원화됐다. retry_no·reduction_rounds 두 컬럼에 같은 값이 들어간다.
		var candidates = List.of(new KeepReserveCandidate("c1", Money.of(1L), 0, Money.ZERO,
				List.of(assignment("card_a", 1))));
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.BEST_IN_REDUCED, 3, 3, 0, candidates, List.of(), true, List.of());

		String publicId = repository.save(
				simulationJobId, scenarioVersionId, 999L, "1.0.0", result,
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 2, null,
				asPersistable(candidates), YearMonth.of(2026, 9));

		Map<String, Object> run = jdbc.queryForMap(
				"SELECT retry_no, reduction_rounds, result_state FROM simulation.optimization_run WHERE public_id = ?",
				publicId);
		assertThat(run.get("retry_no")).isEqualTo(2);
		assertThat(run.get("reduction_rounds")).isEqualTo(2);
		assertThat(run.get("result_state")).isEqualTo("BEST_IN_REDUCED");
	}

	@Test
	void limitsSavedCandidatesToTopK() {
		var candidates = List.of(
				new KeepReserveCandidate("c1", Money.of(1L), 0, Money.ZERO, List.of(assignment("card_a", 1))),
				new KeepReserveCandidate("c2", Money.of(2L), 0, Money.ZERO, List.of(assignment("card_a", 2))),
				new KeepReserveCandidate("c3", Money.of(3L), 0, Money.ZERO, List.of(assignment("card_a", 3))));
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.OPTIMAL, 3, 3, 0, candidates, List.of(), true, List.of());

		String publicId = repository.save(
				simulationJobId, scenarioVersionId, 999L, "1.0.0", result,
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 2, 0, null,
				asPersistable(candidates), YearMonth.of(2026, 9));

		Long count = jdbc.queryForObject("""
				SELECT COUNT(*) FROM simulation.optimization_candidate oc
				JOIN simulation.optimization_run r ON r.optimization_run_id = oc.optimization_run_id
				WHERE r.public_id = ?
				""", Long.class, publicId);
		assertThat(count).isEqualTo(2);
	}

	@Test
	void infeasibleResultSavesRunWithNoCandidatesAndFeasibleFalse() {
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.INFEASIBLE, 10, 10, 10, List.of(), List.of(), true, List.of());

		String publicId = repository.save(
				simulationJobId, scenarioVersionId, 999L, "1.0.0", result,
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, null,
				List.of(), YearMonth.of(2026, 9));

		Map<String, Object> run = jdbc.queryForMap(
				"SELECT feasible, result_state FROM simulation.optimization_run WHERE public_id = ?", publicId);
		assertThat(run.get("feasible")).isEqualTo(false);
		assertThat(run.get("result_state")).isEqualTo("INFEASIBLE");

		Long count = jdbc.queryForObject("""
				SELECT COUNT(*) FROM simulation.optimization_candidate oc
				JOIN simulation.optimization_run r ON r.optimization_run_id = oc.optimization_run_id
				WHERE r.public_id = ?
				""", Long.class, publicId);
		assertThat(count).isZero();
	}

	// --- BE-033: 1등 후보의 월별 목표 평가(V17). OPT-02가 이 값을 그대로 내려 CARD-06 200 응답과
	// 같은 필드 집합이 된다(2026-09-14 사용자 결정 ⓐ). ---

	@Test
	void savesAndReadsBackTopCandidateGoalEvaluation() {
		var candidates = List.of(new KeepReserveCandidate("c1", Money.of(200_000L), 1, Money.of(500_000L),
				List.of(assignment("card_a", 10))));
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.OPTIMAL, 1, 1, 0, candidates, List.of(), true, List.of());
		var goal = new GoalEvaluation(
				List.of(new GoalEvaluation.MonthlyGoal(YearMonth.of(2026, 10), Money.of(10_000_000L),
						Money.of(2_000_000L), Money.of(3_000_000L), Money.of(2_800_000L), Money.of(200_000L))),
				1, Money.of(200_000L), Money.of(-200_000L), null, null, true,
				GoalEvaluation.Status.TARGET_SHORTFALL, "MONTHLY", List.of("월말 자료 기반입니다."));

		String publicId = repository.save(
				simulationJobId, scenarioVersionId, 999L, "1.0.0", result,
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, goal,
				asPersistable(candidates), YearMonth.of(2026, 9));

		var found = repository.findByPublicId(77L, publicId).orElseThrow();
		assertThat(found.goalEvaluation()).isNotNull();
		assertThat(found.goalEvaluation().get("status")).isEqualTo("TARGET_SHORTFALL");
		assertThat(found.goalEvaluation().get("shortfallMonthCount")).isEqualTo(1);
		// 금액은 원 단위 정수로 평탄화돼야 한다 — Money 객체를 그대로 싣지 않는다(FR-NORM-003).
		assertThat(found.goalEvaluation().get("totalShortfall")).isEqualTo(200_000);
		assertThat(found.goalEvaluation().get("minimumGoalMargin")).isEqualTo(-200_000);
		@SuppressWarnings("unchecked")
		List<Map<String, Object>> monthly = (List<Map<String, Object>>) found.goalEvaluation().get("monthly");
		assertThat(monthly).hasSize(1);
		assertThat(monthly.get(0).get("month")).isEqualTo("2026-10");
		assertThat(monthly.get(0).get("endingBalance")).isEqualTo(2_800_000);
	}

	// --- 리뷰 H-3: saveCandidateSimulationResult 를 실제로 실행하는 테스트 (Testcontainers) ---

	@Test
	void savesCandidateSimulationResultAndLinksItByPublicId() {
		var candidate = new KeepReserveCandidate("c1", Money.of(200_000L), 1, Money.of(500_000L),
				List.of(assignment("card_a", 10)));
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.OPTIMAL, 1, 1, 0, List.of(candidate), List.of(), true, List.of());
		var goal = new GoalEvaluation(
				List.of(new GoalEvaluation.MonthlyGoal(YearMonth.of(2026, 10), Money.of(10_000_000L),
						Money.of(2_000_000L), Money.of(3_000_000L), Money.of(2_800_000L), Money.of(200_000L))),
				1, Money.of(200_000L), Money.of(-200_000L), null, null, true,
				GoalEvaluation.Status.TARGET_SHORTFALL, "MONTHLY", List.of());
		var persistable = List.of(new AutoPlacementSearch.PersistableCandidate(
				"c1", "KEEP_RESERVE", 1, false, true, false,
				"현금 부족 없이 월말 목표 미달이 가장 작음 (미달 1개월, 합계 200000원)", List.of(assignment("card_a", 10)), goal));

		String publicId = repository.save(
				simulationJobId, scenarioVersionId, 999L, "1.0.0", result,
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, goal,
				persistable, YearMonth.of(2026, 9));

		Map<String, Object> candidateRow = jdbc.queryForMap("""
				SELECT oc.simulation_result_id, oc.perspective, oc.is_duplicate, oc.selection_reason
				FROM simulation.optimization_candidate oc
				JOIN simulation.optimization_run r ON r.optimization_run_id = oc.optimization_run_id
				WHERE r.public_id = ?
				""", publicId);
		assertThat(candidateRow.get("simulation_result_id")).as("추천안은 simulation_result_id 를 갖는다").isNotNull();
		assertThat(candidateRow.get("perspective")).isEqualTo("KEEP_RESERVE");
		assertThat(candidateRow.get("is_duplicate")).isEqualTo(false);
		assertThat(candidateRow.get("selection_reason")).isEqualTo(
				"현금 부족 없이 월말 목표 미달이 가장 작음 (미달 1개월, 합계 200000원)");

		long resultId = ((Number) candidateRow.get("simulation_result_id")).longValue();
		Map<String, Object> simRun = jdbc.queryForMap("""
				SELECT run.run_type, run.result_type, run.is_representative, run.simulation_job_id
				FROM simulation.simulation_result sr
				JOIN simulation.simulation_run run ON run.simulation_run_id = sr.simulation_run_id
				WHERE sr.simulation_result_id = ?
				""", resultId);
		assertThat(simRun.get("run_type")).isEqualTo("CANDIDATE");
		assertThat(simRun.get("result_type")).isEqualTo("FINAL");
		// 리뷰 H-2 — 후보는 그 시나리오의 "공식 대표 결과"가 아니다. selected 여부는
		// optimization_candidate.selected 로만 표현한다.
		assertThat(simRun.get("is_representative")).as("리뷰 H-2 — 후보는 대표 결과가 아니다").isEqualTo(false);
		assertThat(simRun.get("simulation_job_id")).isEqualTo(simulationJobId);

		// CHECK 제약(simulation_result_safety_margin_ck·simulation_result_shortfall_ck)을
		// 실제로 통과했는지 — INSERT 가 여기까지 왔다는 사실 자체가 통과를 증명하지만, 값도 확인한다.
		Map<String, Object> simResult = jdbc.queryForMap("""
				SELECT minimum_balance, safety_margin, maximum_shortfall, ending_balance, risk_verdict,
				       effective_reserve_amount, minimum_month_end_balance, maximum_month_end_shortfall
				FROM simulation.simulation_result WHERE simulation_result_id = ?
				""", resultId);
		assertThat(simResult.get("minimum_balance")).isEqualTo(2_800_000L);
		assertThat(simResult.get("effective_reserve_amount")).isEqualTo(2_000_000L);
		assertThat(simResult.get("safety_margin")).isEqualTo(800_000L); // 2_800_000 - 2_000_000
		assertThat(simResult.get("maximum_shortfall")).isEqualTo(0L); // minimum_balance >= 0
		assertThat(simResult.get("ending_balance")).isEqualTo(2_800_000L);
		assertThat(simResult.get("risk_verdict")).isEqualTo("SAFE"); // 2_800_000 >= 2_000_000
		assertThat(simResult.get("minimum_month_end_balance")).isEqualTo(2_800_000L);
		assertThat(simResult.get("maximum_month_end_shortfall")).isEqualTo(0L);
	}

	@Test
	void nonEvaluatedCandidateHasNoSimulationResult() {
		// rank 2 는 is_duplicate 로 표시돼 selectForPersistence 가 평가하지 않는다 —
		// goalEvaluation=null 로 넘어오면 simulation_result_id 도 NULL 이어야 한다.
		var candidates = List.of(
				new KeepReserveCandidate("c1", Money.of(1L), 0, Money.ZERO, List.of(assignment("card_a", 1))),
				new KeepReserveCandidate("c2", Money.of(1L), 0, Money.ZERO, List.of(assignment("card_a", 2))));
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.OPTIMAL, 2, 2, 0, candidates, List.of(), true, List.of());
		var persistable = List.of(
				new AutoPlacementSearch.PersistableCandidate(
						"c1", "KEEP_RESERVE", 1, false, true, false, "reason", List.of(assignment("card_a", 1)),
						null),
				new AutoPlacementSearch.PersistableCandidate(
						"c2", "KEEP_RESERVE", 2, true, false, false, "상위 후보와 지표가 같아 중복",
						List.of(assignment("card_a", 2)), null));

		String publicId = repository.save(
				simulationJobId, scenarioVersionId, 999L, "1.0.0", result,
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, null,
				persistable, YearMonth.of(2026, 9));

		List<Map<String, Object>> rows = jdbc.queryForList("""
				SELECT oc.rank_no, oc.simulation_result_id
				FROM simulation.optimization_candidate oc
				JOIN simulation.optimization_run r ON r.optimization_run_id = oc.optimization_run_id
				WHERE r.public_id = ? ORDER BY oc.rank_no
				""", publicId);
		assertThat(rows.get(1).get("simulation_result_id"))
				.as("중복 후보는 goalEvaluation 이 없으므로 simulation_result 도 없다")
				.isNull();
	}

	/** 리뷰 v2.0 L-1 — {@code findImprovementSuggestions} SQL 자체를 실제로 실행해 검증한다. */
	@Test
	void findImprovementSuggestionsReturnsSameProfileNonDuplicateCandidatesInRankOrder() {
		var goal1 = new GoalEvaluation(
				List.of(new GoalEvaluation.MonthlyGoal(YearMonth.of(2026, 10), Money.of(10_000_000L),
						Money.of(2_000_000L), Money.of(3_000_000L), Money.of(2_900_000L), Money.of(100_000L))),
				1, Money.of(100_000L), Money.of(-100_000L), null, null, true,
				GoalEvaluation.Status.TARGET_SHORTFALL, "MONTHLY", List.of());
		var goal2 = new GoalEvaluation(
				List.of(new GoalEvaluation.MonthlyGoal(YearMonth.of(2026, 10), Money.of(10_000_000L),
						Money.of(2_000_000L), Money.of(3_000_000L), Money.of(2_500_000L), Money.of(500_000L))),
				1, Money.of(500_000L), Money.of(-500_000L), null, null, true,
				GoalEvaluation.Status.TARGET_SHORTFALL, "MONTHLY", List.of());
		var candidates = List.of(
				new KeepReserveCandidate("c1", Money.of(100_000L), 1, Money.of(2_900_000L),
						List.of(assignment("card_a", 10))),
				new KeepReserveCandidate("c2", Money.of(500_000L), 1, Money.of(2_500_000L),
						List.of(assignment("card_a", 11))),
				new KeepReserveCandidate("c3", Money.of(500_000L), 1, Money.of(2_500_000L), // c2 와 튜플 동일 — 중복
						List.of(assignment("card_a", 12))));
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.OPTIMAL, 3, 3, 0, candidates, List.of(), true, List.of());
		var persistable = List.of(
				new AutoPlacementSearch.PersistableCandidate(
						"c1", "KEEP_RESERVE", 1, false, true, false, "1순위", List.of(assignment("card_a", 10)),
						goal1),
				new AutoPlacementSearch.PersistableCandidate(
						"c2", "KEEP_RESERVE", 2, false, false, false, "2순위 대안", List.of(assignment("card_a", 11)),
						goal2),
				new AutoPlacementSearch.PersistableCandidate(
						"c3", "KEEP_RESERVE", 3, true, false, false, "상위 후보와 지표가 같아 중복",
						List.of(assignment("card_a", 12)), null)); // 중복 — 평가하지 않는다

		repository.save(
				simulationJobId, scenarioVersionId, 999L, "1.0.0", result,
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, goal1,
				persistable, YearMonth.of(2026, 9));

		var suggestions = repository.findImprovementSuggestions(scenarioVersionId, 999L, "KEEP_RESERVE", 10);

		assertThat(suggestions).as("is_duplicate=true(c3)는 제외되고 나머지는 rank_no 순서다").hasSize(2);
		// candidateId 는 optimization_candidate.public_id 다 — SIM-02 improvementSuggestions[].suggestionId
		// 로 나가는 공개 식별자다. PersistableCandidate.candidateId("c1")는 배정 정규화 키(내부 전용)이며
		// 컬럼으로 저장되지 않으므로 조회로 돌아오지 않는다. 순서·필터가 이 테스트의 검증 대상이고
		// 그것은 rank_no·selection_reason·minimumBalance 로 확인한다.
		assertThat(suggestions.get(0).candidatePublicId()).startsWith("cnd_");
		assertThat(suggestions.get(0).rankNo()).isEqualTo(1);
		assertThat(suggestions.get(0).minimumBalance()).isEqualTo(2_900_000L);
		assertThat(suggestions.get(1).candidatePublicId()).startsWith("cnd_");
		assertThat(suggestions.get(1).rankNo()).isEqualTo(2);
		assertThat(suggestions.get(1).selectionReason()).isEqualTo("2순위 대안");
	}

	@Test
	void findImprovementSuggestionsFiltersByPerspectiveAndLimitsCount() {
		var goal = new GoalEvaluation(
				List.of(new GoalEvaluation.MonthlyGoal(YearMonth.of(2026, 10), Money.of(10_000_000L),
						Money.of(2_000_000L), Money.of(3_000_000L), Money.of(2_900_000L), Money.of(100_000L))),
				1, Money.of(100_000L), Money.of(-100_000L), null, null, true,
				GoalEvaluation.Status.TARGET_SHORTFALL, "MONTHLY", List.of());
		var candidates = List.of(new KeepReserveCandidate("c1", Money.of(100_000L), 1, Money.of(2_900_000L),
				List.of(assignment("card_a", 10))));
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.OPTIMAL, 1, 1, 0, candidates, List.of(), true, List.of());
		var persistable = List.of(new AutoPlacementSearch.PersistableCandidate(
				"c1", "KEEP_RESERVE", 1, false, true, false, "1순위", List.of(assignment("card_a", 10)), goal));

		repository.save(
				simulationJobId, scenarioVersionId, 999L, "1.0.0", result,
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, goal,
				persistable, YearMonth.of(2026, 9));

		assertThat(repository.findImprovementSuggestions(scenarioVersionId, 999L, "MAX_REVENUE", 10))
				.as("다른 관점을 물으면 이 관점의 후보를 섞지 않는다")
				.isEmpty();
		assertThat(repository.findImprovementSuggestions(scenarioVersionId, 999L, "KEEP_RESERVE", 0))
				.as("limit=0 이면 아무것도 담기지 않는다")
				.isEmpty();
		assertThat(repository.findImprovementSuggestions(999_999L, 999L, "KEEP_RESERVE", 10))
				.as("대응하는 (scenarioVersionId, twinVersionId) 탐색이 없으면 빈 리스트다 — 추정하지 않는다")
				.isEmpty();
	}

	@Test
	void goalEvaluationIsNullWhenNoValidCandidate() {
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.INFEASIBLE, 5, 5, 5, List.of(), List.of(), true, List.of("card_a"));

		String publicId = repository.save(
				simulationJobId, scenarioVersionId, 999L, "1.0.0", result,
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, null,
				List.of(), YearMonth.of(2026, 9));

		var found = repository.findByPublicId(77L, publicId).orElseThrow();
		assertThat(found.goalEvaluation())
				.as("유효 후보가 없으면 평가할 배치도 없다 — 빈 객체를 지어내지 않는다")
				.isNull();
	}

	// --- BE-034 §구현범위 5: INFEASIBLE의 conflicts 저장·조회. minimumRelaxations는 OQ-044로
	// MVP 제외가 확정돼 항상 빈 배열임을 검증한다(생성 로직 자체가 없다). ---

	@Test
	void infeasibleResultSavesConflictsButMinimumRelaxationsAlwaysEmpty() {
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.INFEASIBLE, 48, 48, 48, List.of(), List.of(), true,
				List.of("card_a", "card_b"));

		String publicId = repository.save(
				simulationJobId, scenarioVersionId, 999L, "1.0.0", result,
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, null,
				List.of(), YearMonth.of(2026, 9));

		var found = repository.findByPublicId(77L, publicId).orElseThrow();
		assertThat(found.conflicts()).hasSize(1);
		assertThat(found.conflicts().getFirst().constraints()).containsExactly("card_a", "card_b");
		assertThat(found.minimumRelaxations()).as("OQ-044 — MVP 제외, 항상 빈 배열").isEmpty();
	}

	@Test
	void feasibleResultHasEmptyConflictsAndRelaxations() {
		var candidates = List.of(new KeepReserveCandidate("c1", Money.of(1L), 0, Money.ZERO,
				List.of(assignment("card_a", 1))));
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.OPTIMAL, 1, 1, 0, candidates, List.of(), true, List.of());

		String publicId = repository.save(
				simulationJobId, scenarioVersionId, 999L, "1.0.0", result,
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, null,
				asPersistable(candidates), YearMonth.of(2026, 9));

		var found = repository.findByPublicId(77L, publicId).orElseThrow();
		assertThat(found.conflicts()).isEmpty();
		assertThat(found.minimumRelaxations()).isEmpty();
	}
}
