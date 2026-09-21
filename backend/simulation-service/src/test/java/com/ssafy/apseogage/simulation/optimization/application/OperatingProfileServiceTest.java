package com.ssafy.apseogage.simulation.optimization.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.apseogage.simulation.PostgresTestSupport;
import com.ssafy.apseogage.simulation.card.domain.CardEffectSnapshot;
import com.ssafy.apseogage.simulation.card.domain.CardSnapshot;
import com.ssafy.apseogage.simulation.card.infrastructure.JdbcCardSnapshotRepository;
import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.error.ErrorCode;
import com.ssafy.apseogage.simulation.engine.domain.OperatingPolicy;
import com.ssafy.apseogage.simulation.optimization.domain.OptimizationResultState;
import com.ssafy.apseogage.simulation.optimization.infrastructure.JdbcOptimizationRunRepository;
import com.ssafy.apseogage.simulation.run.support.StubTwinSnapshotPort;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * {@link OperatingProfileService} — CARD-06 Track A(동기)/autoPlace=false 경로와 오류 분기
 * (BE-033 Spec 2026-09-14-be033-auto-placement-candidate-search).
 *
 * <p>Track B(비동기 접수)는 {@code n-target}을 낮게 override 해야 해 별도 클래스
 * ({@link OperatingProfileServiceTrackBTest})로 분리한다 — 여기서는 기본값(200)을 그대로 쓴다.
 *
 * <p>{@link StubTwinSnapshotPort}의 기본 fixture 는 3월 25일 -300,000 반복 + 3월 20일 -1,000,000
 * 1회성 지출이 있어 <b>기준선 자체에 이미 Cash Gap 이 있다</b>(1개월차 종료 잔액이 음수). Track A 는
 * Cash Gap 을 Hard Constraint 로 쓰므로, 이 기본값을 그대로 쓰면 모든 후보가 무효가 되어
 * {@code NO_VALID_PLACEMENT}(§테스트 5) 검증에 정확히 맞는다. 나머지 성공 경로 테스트는
 * {@code twins.entries(List.of())}로 흐름을 비워 Cash Gap 이 없는 평평한 기준선을 만든다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestSupport.class, StubTwinSnapshotPort.Config.class})
class OperatingProfileServiceTest {

	private static final long BUSINESS_ID = 77L;
	private static final long STORE_ID = 42L;

	@Autowired private OperatingProfileService service;
	@Autowired private JdbcCardSnapshotRepository cards;
	@Autowired private JdbcTemplate jdbc;
	@Autowired private StubTwinSnapshotPort twins;
	@Autowired private javax.sql.DataSource dataSource;
	@Autowired private com.ssafy.apseogage.simulation.run.application.SimulationJobIntake intake;
	@Autowired private com.ssafy.apseogage.simulation.run.application.SimulationJobWorker worker;
	@Autowired private com.ssafy.apseogage.simulation.card.application.ScenarioPreviewService preview;
	@Autowired private tools.jackson.databind.ObjectMapper mapper;

	@Test
	void onlyInactiveAutoCardsProvideNoSearchableVariable() {
		twins.entries(List.of());
		twins.completeBaseline();
		String id = "scn_" + UUID.randomUUID();
		long version = seedScenarioVersion(id);
		cards.insert(version, frozenRateCard().toBuilder().enabled(false).status("INACTIVE").build(),
				java.time.OffsetDateTime.now());
		assertThatThrownBy(() -> service.evaluate(command(id, true, 1)))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).errorCode()).isEqualTo(ErrorCode.NO_SEARCHABLE_VARIABLE);
	}

	@org.junit.jupiter.params.ParameterizedTest
	@org.junit.jupiter.params.provider.ValueSource(booleans = {false, true})
	void inactiveCardsAreExcludedFromPolicyEvaluationAndSynchronousSearch(boolean autoPlace) {
		twins.entries(List.of());
		twins.completeBaseline();
		String id = "scn_" + UUID.randomUUID();
		long version = seedScenarioVersion(id);
		cards.insert(version, frozenRateCard(), java.time.OffsetDateTime.now());
		cards.insert(version, lockedCard("inactive", YearMonth.of(2026, 4)).toBuilder()
				.enabled(false).status("INACTIVE").effects(List.of(expense(20_000_000))).build(), java.time.OffsetDateTime.now());
		var body = service.evaluate(command(id, autoPlace, 1)).body();
		assertThat(body.goalEvaluation().monthly().getLast().endingBalance().won()).isEqualTo(1_060_000);
		assertThat(body.placements()).extracting(OperatingProfileService.Placement::cardId).containsExactly("card_frozen");
	}

	@Test
	void inactiveCostIsExcludedFromAsynchronousSearchAndFinalSimulation() {
		twins.entries(List.of());
		twins.completeBaseline();
		String id = "scn_" + UUID.randomUUID();
		long version = seedScenarioVersion(id);
		setFrozenPolicy(version);
		cards.insert(version, frozenRateCard(), java.time.OffsetDateTime.now());
		cards.insert(version, lockedCard("inactive", YearMonth.of(2026, 4)).toBuilder()
				.enabled(false).status("INACTIVE").effects(List.of(expense(20_000_000))).build(), java.time.OffsetDateTime.now());
		for (var type : List.of(com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.JobType.OPTIMIZATION,
				com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.JobType.SIMULATION)) {
			var job = intake.accept(new com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.IntakeCommand(
					BUSINESS_ID, STORE_ID, id, type, 1L, 18L, Map.of("horizonMonths", 12, "minimumReserve", 100_000),
					UUID.randomUUID().toString(), "inactive-card", null, 7L));
			worker.dispatch(job.jobId());
			assertThat(jdbc.queryForObject("SELECT status FROM simulation.simulation_job WHERE public_id = ?",
					String.class, job.jobId())).isEqualTo("SUCCEEDED");
		}
		String optimizationJson = jdbc.queryForObject("SELECT goal_evaluation::text FROM simulation.optimization_run", String.class);
		assertThat(optimizationJson).as("inactive cost must not make the active placement infeasible").isNotNull();
		var optimization = mapper.readTree(optimizationJson);
		assertThat(optimization.at("/monthly/11/endingBalance").asLong()).isEqualTo(1_060_000);
		assertThat(jdbc.queryForList("SELECT profile_evaluation::text FROM simulation.simulation_result", String.class))
				.isNotEmpty().allSatisfy(json -> assertThat(mapper.readTree(json).at("/monthly/11/endingBalance").asLong())
						.isEqualTo(1_060_000));
	}

	@Test
	void lookupRejectsWrongStoreAndPreservesFullApprovalScheduleFromFrozenVersion() {
		twins.entries(List.of());
		twins.completeBaseline();
		String id = "scn_" + UUID.randomUUID();
		long version = seedScenarioVersion(id);
		var repeated = autoPlacedCard("card_repeat", month(1), month(3), month(5)).toBuilder()
				.executionMonths(List.of(
						new CardSnapshot.ExecutionMonth(month(1), "AUTO_PLACED", true, null, null, 0, null),
						new CardSnapshot.ExecutionMonth(month(3), "AUTO_PLACED", true, null, null, 1, null)))
				.runDurationMonths(2).build();
		cards.insert(version, repeated, java.time.OffsetDateTime.now());
		cards.insert(version, lockedCard("card_pinned", month(1)), java.time.OffsetDateTime.now());
		var body = service.evaluate(command(id, true, 1)).body();
		var controller = new com.ssafy.apseogage.simulation.optimization.presentation.OptimizationResultController(dataSource);
		assertThatThrownBy(() -> controller.find(body.optimizationId(), BUSINESS_ID, STORE_ID + 1))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException)e).errorCode()).isEqualTo(ErrorCode.OPTIMIZATION_NOT_FOUND);
		// A later current version must never replace the source version's policy/card schedule.
		var versions = new com.ssafy.apseogage.simulation.scenario.infrastructure.JdbcScenarioVersionRepository(dataSource);
		var previous = versions.current(BUSINESS_ID, STORE_ID, id, false);
		var later = versions.copy(previous, 7L, java.time.OffsetDateTime.now(),
				new OperatingPolicy(OperatingPolicy.ProfileType.MAX_REVENUE, null,
						"BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908").toJson());
		jdbc.update("UPDATE simulation.scenario SET current_version_id = ? WHERE public_id = ?", later.versionId(), id);
		var result = controller.find(body.optimizationId(), BUSINESS_ID, STORE_ID);
		var approval = result.plans().getFirst().approval();
		assertThat(approval).isNotNull();
		assertThat(approval.source().scenarioVersion()).isEqualTo(1);
		assertThat(approval.operatingPolicy().reserveRatio()).isEqualByComparingTo("0.10");
		assertThat(approval.moves()).extracting(PlacementApproval.Move::cardId).containsExactly("card_repeat");
		assertThat(result.plans().getFirst().kept()).anySatisfy(kept -> assertThat(kept.get("cardId")).isEqualTo("card_pinned"));
		var move = approval.moves().getFirst();
		assertThat(move.executionMonths()).hasSize(2);
		assertThat(java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.parse(move.executionMonths().get(0)),
				YearMonth.parse(move.executionMonths().get(1)))).isEqualTo(2);
		assertThat(move.allowedMonths()).containsExactly(month(1).toString(), month(3).toString(), month(5).toString());
		assertThat(move.runDurationMonths()).isEqualTo(2);
		assertThat(result.plans().getFirst().changes().getFirst().get("to")).isEqualTo(move.executionMonths());
		assertThat(body.placements().getFirst().executionMonths()).hasSize(2);
		jdbc.update("UPDATE simulation.simulation_job SET input = '{}'::jsonb");
		assertThat(controller.find(body.optimizationId(), BUSINESS_ID, STORE_ID).plans())
				.allSatisfy(plan -> assertThat(plan.approval()).isNull());
	}

	@Test
	void asynchronousSearchUsesRequestedPolicyInsteadOfSavedScenarioPolicy() {
		twins.entries(List.of());
		twins.completeBaseline();
		String id = "scn_" + UUID.randomUUID();
		long version = seedScenarioVersion(id);
		setFrozenPolicy(version); // saved ratio 10%, requested ratio 30%
		cards.insert(version, frozenRateCard(), java.time.OffsetDateTime.now());
		var requested = new OperatingPolicy(OperatingPolicy.ProfileType.KEEP_RESERVE, new BigDecimal("0.30"),
				"BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908");
		var job = intake.accept(new com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.IntakeCommand(
				BUSINESS_ID, STORE_ID, id, com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.JobType.OPTIMIZATION,
				1L, 18L, Map.of("minimumReserve", 0, "operatingPolicy", mapper.readValue(requested.toJson(), Map.class),
						"placementScheduleVersion", 1), UUID.randomUUID().toString(), "requested-policy", null, 7L));
		worker.dispatch(job.jobId());
		var goal = mapper.readTree(jdbc.queryForObject("SELECT goal_evaluation::text FROM simulation.optimization_run", String.class));
		assertThat(goal.at("/monthly/0/targetBalance").asLong()).isEqualTo(600_000);
	}

	@org.junit.jupiter.params.ParameterizedTest
	@org.junit.jupiter.params.provider.ValueSource(booleans = {false, true})
	void frozenBaselineReachesBothSynchronousPathsAndPersistedCandidates(boolean autoPlace) {
		twins.entries(List.of());
		twins.completeBaseline();
		String id = "scn_" + UUID.randomUUID();
		long version = seedScenarioVersion(id);
		cards.insert(version, frozenRateCard(), java.time.OffsetDateTime.now());
		var body = service.evaluate(command(id, autoPlace, 1)).body();
		assertThat(body.goalEvaluation().monthly()).hasSize(12);
		assertThat(body.goalEvaluation().monthly().getFirst().baselineRevenue().won()).isEqualTo(2_000_000);
		assertThat(body.goalEvaluation().monthly().getFirst().targetBalance().won()).isEqualTo(200_000);
		assertThat(body.goalEvaluation().monthly().getLast().endingBalance().won()).isEqualTo(1_060_000);
		if (autoPlace) {
			var result = new com.ssafy.apseogage.simulation.optimization.presentation.OptimizationResultController(dataSource)
					.find(body.optimizationId(), BUSINESS_ID);
			var approval = mapper.valueToTree(result).at("/plans/0/approval");
			assertThat(approval.at("/source/scenarioVersion").asLong()).isEqualTo(1);
			assertThat(approval.at("/source/twinVersion").asLong()).isEqualTo(4417);
			assertThat(approval.at("/source/engineVersion").asText()).isEqualTo(body.source().engineVersion());
			assertThat(approval.at("/operatingPolicy/profileType").asText()).isEqualTo("KEEP_RESERVE");
			assertThat(approval.at("/moves/0/cardId").asText()).isEqualTo("card_frozen");
			assertThat(approval.at("/moves/0/allowedMonths").size()).isEqualTo(2);
		}
		if (autoPlace) assertFrozenOptimizationPersistence(version);
	}

	@Test
	void frozenBaselineReachesAsynchronousSearchWinnerAndPersistedCandidates() {
		twins.entries(List.of());
		twins.completeBaseline();
		String id = "scn_" + UUID.randomUUID();
		long version = seedScenarioVersion(id);
		setFrozenPolicy(version);
		cards.insert(version, frozenRateCard(), java.time.OffsetDateTime.now());
		var job = intake.accept(new com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.IntakeCommand(
				BUSINESS_ID, STORE_ID, id, com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.JobType.OPTIMIZATION,
				1L, 18L, Map.of("horizonMonths", 12, "minimumReserve", 100_000),
				UUID.randomUUID().toString(), "frozen-optimization", null, 7L));
		worker.dispatch(job.jobId());
		assertFrozenOptimizationPersistence(version);
	}

	@org.junit.jupiter.params.ParameterizedTest
	@org.junit.jupiter.params.provider.ValueSource(booleans = {false, true})
	void frozenBaselineProducesSameGoalInPreviewAndNormalWorker(boolean withCard) {
		twins.entries(List.of());
		twins.completeBaseline();
		String id = "scn_" + UUID.randomUUID();
		long version = seedScenarioVersion(id);
		setFrozenPolicy(version);
		if (withCard) cards.insert(version, frozenRateCard(), java.time.OffsetDateTime.now());
		var shown = preview.preview(new com.ssafy.apseogage.simulation.card.application.CardStorageService.Scope(7L, BUSINESS_ID, STORE_ID),
				id, 18L, 1L, 1L, "frozen-preview");
		var json = mapper.valueToTree(shown.goalEvaluation());
		assertThat(json.path("monthly").size()).isEqualTo(12);
		assertThat(json.at("/monthly/0/baselineRevenue").asLong()).isEqualTo(2_000_000);
		assertThat(json.at("/monthly/0/targetBalance").asLong()).isEqualTo(200_000);
		assertThat(shown.monthly().getLast().endingBalance()).isEqualTo(withCard ? 1_060_000 : 1_000_000);
		var job = intake.accept(new com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.IntakeCommand(
				BUSINESS_ID, STORE_ID, id, com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.JobType.SIMULATION,
				1L, 18L, Map.of("horizonMonths", 12, "minimumReserve", 100_000),
				UUID.randomUUID().toString(), "frozen-normal", null, 7L));
		worker.dispatch(job.jobId());
		var saved = mapper.readTree(jdbc.queryForObject("SELECT profile_evaluation::text FROM simulation.simulation_result", String.class));
		assertThat(saved.at("/monthly/0/baselineRevenue").asLong()).isEqualTo(2_000_000);
		assertThat(saved.at("/monthly/0/targetBalance").asLong()).isEqualTo(200_000);
		assertThat(saved.at("/monthly/11/endingBalance").asLong()).isEqualTo(shown.monthly().getLast().endingBalance());
		var metadata = mapper.readTree(jdbc.queryForObject("SELECT input_snapshot::text FROM simulation.simulation_run", String.class));
		assertThat(metadata.at("/baselineProvenance/asOf").asText()).isEqualTo("2026-03-02T00:00:00Z");
		assertThat(metadata.at("/baselineProvenance/modelVersion").asText()).isEqualTo("fixture-model-v1");
		assertThat(jdbc.queryForObject("SELECT reserve_source FROM simulation.simulation_result", String.class)).isEqualTo("BUSINESS_SETTING");
	}

	private void setFrozenPolicy(long version) {
		jdbc.update("UPDATE simulation.scenario_version SET operating_policy = ?::jsonb WHERE scenario_version_id = ?",
				mapper.writeValueAsString(keepReserve()), version);
	}

	private void assertFrozenOptimizationPersistence(long version) {
		String goalJson = jdbc.queryForObject("SELECT goal_evaluation::text FROM simulation.optimization_run WHERE scenario_version_id = ?", String.class, version);
		assertThat(goalJson).as("complete frozen denominators produce an evaluable winning placement").isNotNull();
		var goal = mapper.readTree(goalJson);
		assertThat(goal.at("/monthly/0/baselineRevenue").asLong()).isEqualTo(2_000_000);
		assertThat(goal.at("/monthly/0/targetBalance").asLong()).isEqualTo(200_000);
		assertThat(goal.at("/monthly/11/endingBalance").asLong()).isEqualTo(1_060_000);
		// Expense denominator must reach search, not only winner evaluation: it makes the bonus MAX_REVENUE perspective evaluable.
		assertThat(jdbc.queryForObject("SELECT count(*) FROM simulation.optimization_candidate WHERE perspective = 'MAX_REVENUE'", Long.class)).isPositive();
		var candidates = jdbc.queryForList("SELECT r.profile_evaluation::text FROM simulation.optimization_candidate c JOIN simulation.simulation_result r ON r.simulation_result_id = c.simulation_result_id WHERE c.perspective = 'KEEP_RESERVE'", String.class);
		assertThat(candidates).isNotEmpty();
		for (String candidate : candidates) {
			assertThat(mapper.readTree(candidate).at("/monthly/0/baselineRevenue").asLong()).isEqualTo(2_000_000);
			assertThat(mapper.readTree(candidate).at("/monthly/11/endingBalance").asLong()).isEqualTo(1_060_000);
		}
	}

	private static CardSnapshot frozenRateCard() {
		var card = autoPlacedCard("card_frozen", month(1), month(2));
		var costRate = expense(100_000).toBuilder().effectId("eff_frozen_cost").effectType("COST_RATE")
				.amount(null).valueType("RATE").unit("RATE").rate(new BigDecimal("0.10"))
				.paymentTerms(null).effectRole("BUTTERFLY").periodAnchor("FIRST_EXECUTION").rateBasis("BASELINE_OPERATING_EXPENSE")
				.changeCause("USER_ESTIMATE").displayOrder(1).build();
		var salesRate = costRate.toBuilder().effectId("eff_frozen_sales").effectType("SALES_RATE")
				.direction("IN").rateBasis("BASELINE_REVENUE").changeCause("SALES_VOLUME").displayOrder(2).build();
		return card.toBuilder().effects(List.of(card.effects().getFirst(), costRate, salesRate)).build();
	}

	private JdbcOptimizationRunRepository runs;

	@BeforeEach
	void reset() {
		truncateOwnedTables();
		twins.reset();
		runs = new JdbcOptimizationRunRepository(dataSource);
	}

	/**
	 * <b>끝나고도 치운다.</b> Track A는 {@code simulation_job}과 그것을 FK로 참조하는
	 * {@code optimization_run}을 남기는데, 이 클래스는 {@code @SpringBootTest} 컨텍스트를
	 * {@code SimulationJobWorkerTest}와 공유한다(같은 프로파일·같은 {@code @Import}) — 즉 같은
	 * 컨테이너·같은 DB다. 여기서 만든 행을 남겨두면 그쪽 {@code reset()}의 {@code jobs.deleteAll()}이
	 * {@code optimization_run_simulation_job_id_fk} 위반으로 깨진다. {@code SimulationJobWorkerTest}가
	 * 이미 같은 이유로 {@code @AfterEach cleanRunsAndResults()}를 두고 있다 — 같은 규약을 따른다.
	 */
	@AfterEach
	void cleanOptimizationRows() {
		truncateOwnedTables();
	}

	private void truncateOwnedTables() {
		jdbc.execute("TRUNCATE simulation.optimization_candidate, simulation.optimization_run, "
				+ "simulation.simulation_job, simulation.scenario_version, simulation.scenario CASCADE");
	}

	private static OperatingPolicy keepReserve() {
		return new OperatingPolicy(OperatingPolicy.ProfileType.KEEP_RESERVE, new BigDecimal("0.10"),
				"BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908");
	}

	private long seedScenarioVersion(String scenarioId) {
		long scenarioPk = jdbc.queryForObject("""
				INSERT INTO simulation.scenario
				  (business_id, store_id, created_by_user_id, name, status, created_at, updated_at, public_id)
				VALUES (?, ?, 7, 'operating-profile fixture', 'DRAFT', now(), now(), ?)
				RETURNING scenario_id
				""", Long.class, BUSINESS_ID, STORE_ID, scenarioId);
		long versionId = jdbc.queryForObject("""
				INSERT INTO simulation.scenario_version
				  (scenario_id, base_twin_version_id, version_no, created_at, created_by_user_id)
				VALUES (?, 1, 1, now(), 7)
				RETURNING scenario_version_id
				""", Long.class, scenarioPk);
		jdbc.update("UPDATE simulation.scenario SET current_version_id = ? WHERE scenario_id = ?",
				versionId, scenarioPk);
		return versionId;
	}

	/**
	 * 완전한 효과 하나. BE-034 의 접수 검증({@code CardExecutionValidator})이 요구하는 필드를 전부
	 * 채운다 — 하나라도 비면 CARD-06 이 {@code 422 INCOMPLETE_CARD_EXISTS} 로 막힌다.
	 */
	private static CardEffectSnapshot expense(long amount) {
		return CardEffectSnapshot.builder()
				.effectId("eff_" + UUID.randomUUID().toString().substring(0, 30))
				.name("expense").inputMode("DIRECT").valueType("AMOUNT").recurrence("NONE").displayOrder(0)
				.effectSource("USER").userConfirmed(true).effectRole("DIRECT").enabled(true)
				.valueDirection("INCREASE").valueOperation("DELTA").scopeType("STORE").changeCause("COST_CHANGE")
				.effectType("ONE_TIME").unit("AMOUNT").direction("OUT").amount(amount)
				.paymentTerms("{\"mode\":\"LUMP_SUM\",\"installmentMonths\":1,\"upfrontRate\":0}")
				.periodAnchor("EACH_EXECUTION").startOffsetMonth(0).durationMonths(1)
				.createdAt(java.time.OffsetDateTime.now()).build();
	}

	/** 기준월(오늘)로부터 {@code offset} 개월 뒤. 접수 검증이 실행 월을 [오늘, 오늘+11] 로 제한한다. */
	private static YearMonth month(int offset) {
		return YearMonth.now().plusMonths(offset);
	}

	/**
	 * 자동 배치 위임 카드. <b>현재 배치(executionMonths)도 있어야 한다</b> — BE-034 기준으로
	 * 실행 월 미선택은 미완성 카드다(card.md CARD-06 §3). CARD-06 은 "아직 안 놓은 카드를 놓는 것"이
	 * 아니라 "이미 놓인 카드를 허용 범위 안에서 옮기는 것"이다. 현재 배치는 허용월의 첫 달로 둔다.
	 */
	private static CardSnapshot autoPlacedCard(String id, YearMonth... allowed) {
		return CardSnapshot.builder()
				.cardId(id).kind("DECISION").actionType("EQUIPMENT").title("card").status("READY")
				.source("USER_INPUT").createdAt(java.time.OffsetDateTime.now())
				.updatedAt(java.time.OffsetDateTime.now()).aiSummaryStatus("NONE")
				.locked(false).enabled(true).userConfirmed(true).scheduleMode("AUTO_PLACED")
				.creationMethod("DIRECT").runDurationMonths(1).effects(List.of(expense(100_000L)))
				.executionMonths(List.of(
						new CardSnapshot.ExecutionMonth(allowed[0], "AUTO_PLACED", true, null, null, 0, null)))
				.allowedMonths(List.of(allowed).stream().map(m -> new CardSnapshot.AllowedMonth(m, null)).toList())
				.build();
	}

	/** 허용월이 하나뿐이라 옮길 곳이 없는 카드 — {@code autoPlace=false} 경로용. */
	private static CardSnapshot placedAutoCard(String id, YearMonth executed) {
		return autoPlacedCard(id, executed);
	}

	private static CardSnapshot lockedCard(String id, YearMonth executed) {
		return CardSnapshot.builder()
				.cardId(id).kind("DECISION").actionType("STAFF").title("locked card").status("READY")
				.source("USER_INPUT").createdAt(java.time.OffsetDateTime.now())
				.updatedAt(java.time.OffsetDateTime.now()).aiSummaryStatus("NONE")
				.locked(true).enabled(true).userConfirmed(true).scheduleMode("USER_SELECTED")
				.creationMethod("DIRECT").runDurationMonths(1).effects(List.of(expense(50_000L)))
				.executionMonths(List.of(
						new CardSnapshot.ExecutionMonth(executed, "USER_SELECTED", true, null, null, 0, null)))
				.allowedMonths(List.of())
				.build();
	}

	private OperatingProfileService.Command command(String scenarioId, boolean autoPlace, long expectedScenarioVersion) {
		return new OperatingProfileService.Command(BUSINESS_ID, STORE_ID, scenarioId, keepReserve(), autoPlace,
				expectedScenarioVersion, StubTwinSnapshotPort.TWIN_VERSION_ID, UUID.randomUUID().toString(),
				UUID.randomUUID().toString());
	}

	@Test
	@DisplayName("autoPlace=false — 탐색 없이 현재 배치 그대로 평가한다")
	void autoPlaceFalseEvaluatesWithoutSearch() {
		twins.entries(List.of());
		String scenarioId = "scn_" + UUID.randomUUID();
		long versionId = seedScenarioVersion(scenarioId);
		cards.insert(versionId, placedAutoCard("card_a", month(1)), java.time.OffsetDateTime.now());

		OperatingProfileService.Outcome outcome = service.evaluate(command(scenarioId, false, 1));

		assertThat(outcome.isAsync()).isFalse();
		OperatingProfileService.SyncBody body = outcome.body();
		assertThat(body.resultKind()).isEqualTo("PREVIEW");
		assertThat(body.searchEvidence().generatedCandidates()).isEqualTo(1);
		assertThat(body.searchEvidence().evaluatedCandidates()).isEqualTo(1);
		assertThat(body.searchEvidence().resultState()).isEqualTo(OptimizationResultState.OPTIMAL.name());
		assertThat(body.placements()).hasSize(1);
		assertThat(body.placements().get(0).executionMonths()).containsExactly(month(1));
		// autoPlace=false 는 탐색을 하지 않으므로 감사용 optimization_run 을 만들지 않는다.
		assertThat(body.optimizationId()).isNull();
	}

	/**
	 * N ≤ N_TARGET 이면 Track A(동기)로 전수 탐색한다 — 그런데 <b>KEEP_RESERVE 는 오늘 이 경로에서
	 * 항상 무효 판정이 난다.</b> {@code OperatingProfileService.runTrackA}가 {@code baselineRevenue}를
	 * 항상 {@code null}로 넘기기 때문에(OQ-031, Worker의 Track B와 동일 — 아직 FIN-I01이 월별 매출
	 * 전망을 주지 않는다) {@code MonthlyGoals.of}가 {@code null}을 반환하고, 모든 후보가
	 * {@code goalEvaluable=false}로 순위에서 제외돼(BR-007, 0원 추정 금지) 결과가 무조건
	 * {@code INFEASIBLE}이 된다 — Cash Gap 유무와 무관하다.
	 *
	 * <p>그래서 이 테스트는 "성공 응답"이 아니라 <b>Cash Gap 이 없는데도 무효인 경우</b>를 검증한다
	 * — {@code rejectedByConstraint=0}(하드 제약 위반은 0건)인데 여전히 {@code NO_VALID_PLACEMENT}인
	 * 것으로, Cash Gap 이 원인인 {@link #noValidPlacementWhenBaselineHasCashGap}과 원인이 다름을
	 * 구분해서 보여준다. Track A의 성공 응답 조립(승리 후보 병합·GoalEvaluation 재구성·
	 * {@code optimization_run} feasible=true 저장)은 FIN-I01이 {@code baselineRevenue}를 주기
	 * 전까지는 실제 운영 조건에서 도달할 수 없는 코드 경로라 이 테스트 스위트로 검증할 수 없다 —
	 * {@link com.ssafy.apseogage.simulation.optimization.application.OptimizationJobExecutorTest}가
	 * baselineRevenue 를 직접 주입해 그 경로(도메인 계산 자체)를 이미 검증한다.
	 */
	@Test
	@DisplayName("N ≤ N_TARGET — Track A(동기)로 전수 탐색한다. baselineRevenue 가 없어(OQ-031) "
			+ "Cash Gap 이 없어도 NO_VALID_PLACEMENT 다")
	void smallSearchSpaceRunsSynchronouslyButInfeasibleWithoutBaselineRevenue() {
		twins.entries(List.of());
		String scenarioId = "scn_" + UUID.randomUUID();
		long versionId = seedScenarioVersion(scenarioId);
		cards.insert(versionId, autoPlacedCard("card_a", month(1), month(2)),
				java.time.OffsetDateTime.now());

		assertThatThrownBy(() -> service.evaluate(command(scenarioId, true, 1)))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).errorCode())
				.isEqualTo(ErrorCode.NO_VALID_PLACEMENT);

		Long runCount = jdbc.queryForObject(
				"SELECT COUNT(*) FROM simulation.optimization_run r "
						+ "JOIN simulation.simulation_job j ON j.simulation_job_id = r.simulation_job_id "
						+ "WHERE j.scenario_version_id = ?",
				Long.class, versionId);
		assertThat(runCount).as("N ≤ N_TARGET 이었으므로 Track A(동기)가 실행돼 감사 행을 남긴다").isEqualTo(1L);
		Map<String, Object> run = jdbc.queryForMap(
				"SELECT * FROM simulation.optimization_run r "
						+ "JOIN simulation.simulation_job j ON j.simulation_job_id = r.simulation_job_id "
						+ "WHERE j.scenario_version_id = ?",
				versionId);
		assertThat(run.get("generated_candidates")).isEqualTo(2);
		assertThat(run.get("rejected_by_constraint"))
				.as("Cash Gap 위반은 0건 — 무효 사유가 하드 제약이 아니라 goalEvaluable=false(OQ-031)임을 구분한다")
				.isEqualTo(0);
	}

	@Test
	@DisplayName("같은 사업장에 RUNNING Job 이 있으면 500 이 아니라 409 OPTIMIZATION_ALREADY_RUNNING 이다")
	void concurrentRunningJobIsRejectedWithConflict() {
		twins.entries(List.of());
		String scenarioId = "scn_" + UUID.randomUUID();
		long versionId = seedScenarioVersion(scenarioId);
		cards.insert(versionId, autoPlacedCard("card_a", month(1), month(2)),
				java.time.OffsetDateTime.now());
		// 같은 사업장의 다른 계산이 이미 실행 중 — INF-004 "사업장당 RUNNING 하나" 규칙에 걸린다.
		jdbc.update("""
				INSERT INTO simulation.simulation_job
				  (business_id, store_id, scenario_version_id, job_type, trigger_type, status,
				   retry_count, max_retries, requested_at, created_at, updated_at,
				   generated_candidate_count, evaluated_candidate_count, valid_candidate_count, public_id,
				   twin_version_no, operation_scope, scenario_public_id, scenario_version_no, attempt_no,
				   processed_count, retryable)
				VALUES (?, ?, ?, 'SIMULATION', 'USER_REQUESTED', 'RUNNING', 0, 3, now(), now(), now(),
				        0, 0, 0, ?, 999, 'SIMULATION', ?, 1, 1, 0, false)
				""", BUSINESS_ID, STORE_ID, versionId, "job_" + UUID.randomUUID().toString().substring(0, 30),
				scenarioId);

		assertThatThrownBy(() -> service.evaluate(command(scenarioId, true, 1)))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).errorCode())
				.isEqualTo(ErrorCode.OPTIMIZATION_ALREADY_RUNNING);

		Long auditRows = jdbc.queryForObject(
				"SELECT COUNT(*) FROM simulation.simulation_job WHERE job_type = 'OPTIMIZATION'", Long.class);
		assertThat(auditRows)
				.as("선점 실패는 트랜잭션을 롤백한다 — QUEUED 로 남으면 Worker 가 같은 탐색을 또 돌린다")
				.isZero();
	}

	@Test
	@DisplayName("N 이 하드 상한을 넘으면 접수하지 않고 422 SEARCH_SPACE_TOO_LARGE 다 (details 에 조합 수)")
	void searchSpaceOverHardLimitIsRejected() {
		twins.entries(List.of());
		String scenarioId = "scn_" + UUID.randomUUID();
		long versionId = seedScenarioVersion(scenarioId);
		// 카드 6장 × 허용월 12개 = 12^6 = 2,985,984 > 기본 상한 1,000,000.
		YearMonth[] twelveMonths = new YearMonth[12];
		for (int i = 0; i < 12; i++) {
			twelveMonths[i] = month(i);
		}
		for (int c = 0; c < 6; c++) {
			cards.insert(versionId, autoPlacedCard("card_" + c, twelveMonths), java.time.OffsetDateTime.now());
		}

		BusinessException thrown = (BusinessException) org.assertj.core.api.Assertions
				.catchThrowable(() -> service.evaluate(command(scenarioId, true, 1)));

		assertThat(thrown).isNotNull();
		assertThat(thrown.errorCode()).isEqualTo(ErrorCode.SEARCH_SPACE_TOO_LARGE);
		assertThat(thrown.details()).isNotEmpty();
		assertThat(thrown.details().get(0).field()).isEqualTo("searchSpace.combinations");
		assertThat(thrown.details().get(0).reason()).isEqualTo("2985984");
		assertThat(thrown.details())
				.as("무엇을 줄여야 하는지 — 허용월이 많은 카드를 함께 알려준다")
				.anyMatch(d -> d.field().endsWith(".allowedMonths"));

		Long jobRows = jdbc.queryForObject("SELECT COUNT(*) FROM simulation.simulation_job", Long.class);
		assertThat(jobRows).as("상한 초과는 Job 을 만들지 않는다 — Track B 접수도 하지 않는다").isZero();
	}

	@Test
	@DisplayName("모든 카드가 잠겨 있으면 NO_SEARCHABLE_VARIABLE 이다")
	void noSearchableVariableWhenAllCardsLocked() {
		twins.entries(List.of());
		String scenarioId = "scn_" + UUID.randomUUID();
		long versionId = seedScenarioVersion(scenarioId);
		cards.insert(versionId, lockedCard("card_locked", month(1)), java.time.OffsetDateTime.now());

		assertThatThrownBy(() -> service.evaluate(command(scenarioId, true, 1)))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).errorCode())
				.isEqualTo(ErrorCode.NO_SEARCHABLE_VARIABLE);
	}

	@Test
	@DisplayName("expectedScenarioVersion 이 현재 버전과 다르면 VERSION_CONFLICT 다")
	void versionConflictWhenExpectedScenarioVersionMismatches() {
		twins.entries(List.of());
		String scenarioId = "scn_" + UUID.randomUUID();
		seedScenarioVersion(scenarioId);

		assertThatThrownBy(() -> service.evaluate(command(scenarioId, true, 2)))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).errorCode())
				.isEqualTo(ErrorCode.VERSION_CONFLICT);
	}

	@Test
	@DisplayName("기준선 자체에 Cash Gap 이 있으면(Hard Constraint 위반) NO_VALID_PLACEMENT — 감사 기록은 남는다")
	void noValidPlacementWhenBaselineHasCashGap() {
		// StubTwinSnapshotPort 기본 fixture — 반복 지출로 1개월차부터 이미 Cash Gap 이다(§클래스 주석).
		String scenarioId = "scn_" + UUID.randomUUID();
		long versionId = seedScenarioVersion(scenarioId);
		cards.insert(versionId, autoPlacedCard("card_a", month(1), month(2)),
				java.time.OffsetDateTime.now());

		assertThatThrownBy(() -> service.evaluate(command(scenarioId, true, 1)))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).errorCode())
				.isEqualTo(ErrorCode.NO_VALID_PLACEMENT);

		Long runCount = jdbc.queryForObject(
				"SELECT COUNT(*) FROM simulation.optimization_run r "
						+ "JOIN simulation.simulation_job j ON j.simulation_job_id = r.simulation_job_id "
						+ "WHERE j.scenario_version_id = ?",
				Long.class, versionId);
		assertThat(runCount).as("Track A 는 422 여도 감사 행을 남긴다(Spec §구현범위 8)").isEqualTo(1L);
	}
}
