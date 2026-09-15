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
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, null);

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
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 2, null);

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
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 2, 0, null);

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
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, null);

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
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, goal);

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

	@Test
	void goalEvaluationIsNullWhenNoValidCandidate() {
		var result = new AutoPlacementSearch.Result(
				OptimizationResultState.INFEASIBLE, 5, 5, 5, List.of(), List.of(), true, List.of("card_a"));

		String publicId = repository.save(
				simulationJobId, scenarioVersionId, 999L, "1.0.0", result,
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, null);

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
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, null);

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
				Instant.parse("2026-09-14T00:00:00Z"), Instant.parse("2026-09-14T00:01:00Z"), 10, 0, null);

		var found = repository.findByPublicId(77L, publicId).orElseThrow();
		assertThat(found.conflicts()).isEmpty();
		assertThat(found.minimumRelaxations()).isEmpty();
	}
}
