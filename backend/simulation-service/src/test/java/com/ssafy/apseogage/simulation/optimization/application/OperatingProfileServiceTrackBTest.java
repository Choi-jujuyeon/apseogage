package com.ssafy.apseogage.simulation.optimization.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.simulation.PostgresTestSupport;
import com.ssafy.apseogage.simulation.card.domain.CardEffectSnapshot;
import com.ssafy.apseogage.simulation.card.domain.CardSnapshot;
import com.ssafy.apseogage.simulation.card.infrastructure.JdbcCardSnapshotRepository;
import com.ssafy.apseogage.simulation.engine.domain.OperatingPolicy;
import com.ssafy.apseogage.simulation.run.domain.JobStatus;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationJobRepository;
import com.ssafy.apseogage.simulation.run.support.StubTwinSnapshotPort;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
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
import org.springframework.test.context.TestPropertySource;

/**
 * {@link OperatingProfileService} Track B(비동기 접수) — {@code n-target=0}으로 강제 override 해
 * N ≥ 1 인 모든 요청이 접수 경로를 타게 만든다. 이 property 하나 때문에 Spring 컨텍스트가
 * {@link OperatingProfileServiceTest}(기본값 200)와 분리된다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestSupport.class, StubTwinSnapshotPort.Config.class})
@TestPropertySource(properties = "apseogage.optimization.n-target=0")
class OperatingProfileServiceTrackBTest {

	private static final long BUSINESS_ID = 77L;
	private static final long STORE_ID = 42L;

	@Autowired private OperatingProfileService service;
	@Autowired private JdbcCardSnapshotRepository cards;
	@Autowired private JdbcTemplate jdbc;
	@Autowired private StubTwinSnapshotPort twins;
	@Autowired private SimulationJobRepository jobs;
	@Autowired private com.ssafy.apseogage.simulation.run.application.SimulationJobQuery query;

	@BeforeEach
	void reset() {
		truncateOwnedTables();
		twins.reset();
	}

	/** 끝나고도 치운다 — 이유는 {@link OperatingProfileServiceTest#cleanOptimizationRows()}와 같다. */
	@AfterEach
	void cleanOptimizationRows() {
		truncateOwnedTables();
	}

	private void truncateOwnedTables() {
		jdbc.execute("TRUNCATE simulation.optimization_candidate, simulation.optimization_run, "
				+ "simulation.simulation_job, simulation.scenario_version, simulation.scenario CASCADE");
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

	@Test
	@DisplayName("N > N_TARGET(0) — 202 접수만 하고 즉시 반환한다 (실제 탐색·저장은 Worker 가 한다)")
	void acceptsAsyncWhenSearchSpaceExceedsTarget() {
		twins.entries(List.of());
		String scenarioId = "scn_" + UUID.randomUUID();
		long versionId = seedScenarioVersion(scenarioId);
		YearMonth placed = YearMonth.now().plusMonths(1);
		CardSnapshot card = CardSnapshot.builder()
				.cardId("card_a").kind("DECISION").actionType("EQUIPMENT").title("card").status("READY").source("USER_INPUT").createdAt(java.time.OffsetDateTime.now()).updatedAt(java.time.OffsetDateTime.now()).aiSummaryStatus("NONE")
				.locked(false).enabled(true).userConfirmed(true).scheduleMode("AUTO_PLACED")
				.creationMethod("DIRECT").runDurationMonths(1).effects(List.of(expense(100_000L)))
				.executionMonths(List.of(new CardSnapshot.ExecutionMonth(placed, "AUTO_PLACED", true, null, null, 0, null)))
				.allowedMonths(List.of(new CardSnapshot.AllowedMonth(placed, null)))
				.build();
		cards.insert(versionId, card, java.time.OffsetDateTime.now());

		OperatingPolicy policy = new OperatingPolicy(OperatingPolicy.ProfileType.KEEP_RESERVE,
				new BigDecimal("0.10"), "BASELINE_REVENUE", "MONTH_END_CASH_BALANCE", "V6_20260908");
		OperatingProfileService.Command command = new OperatingProfileService.Command(
				BUSINESS_ID, STORE_ID, scenarioId, policy, true, 1, StubTwinSnapshotPort.TWIN_VERSION_ID,
				UUID.randomUUID().toString(), UUID.randomUUID().toString(), 953L);

		OperatingProfileService.Outcome outcome = service.evaluate(command);

		assertThat(outcome.isAsync()).isTrue();
		OperatingProfileService.AcceptedJob accepted = outcome.accepted();
		assertThat(accepted.type()).isEqualTo("OPTIMIZATION");
		assertThat(accepted.status()).isEqualTo("QUEUED");
		assertThat(accepted.reused()).isFalse();
		assertThat(accepted.jobId()).isNotBlank();

		var job = jobs.findByPublicIdAndBusinessId(accepted.jobId(), BUSINESS_ID).orElseThrow();
		assertThat(job.getStatus()).isEqualTo(JobStatus.QUEUED);
		assertThat(job.getJobType()).isEqualTo("OPTIMIZATION");
		assertThat(job.getRequestedByUserId()).isEqualTo(953L);
		assertThat(query.findOwned(953L, BUSINESS_ID, accepted.jobId())).isPresent();
		assertThat(query.findOwned(954L, BUSINESS_ID, accepted.jobId())).isEmpty();
		assertThat(query.findOwned(953L, BUSINESS_ID + 1, accepted.jobId())).isEmpty();
		var input = tools.jackson.databind.json.JsonMapper.builder().build().readTree(job.getInput());
		assertThat(input.at("/operatingPolicy/profileType").asText()).isEqualTo("KEEP_RESERVE");
		assertThat(input.at("/operatingPolicy/reserveRatio").decimalValue()).isEqualByComparingTo("0.10");
	}
}
