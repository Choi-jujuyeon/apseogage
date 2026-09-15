package com.ssafy.apseogage.simulation.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.apseogage.simulation.PostgresTestSupport;
import com.ssafy.apseogage.simulation.outbox.infrastructure.OutboxEventRepository;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.IntakeCommand;
import com.ssafy.apseogage.simulation.run.application.SimulationJobIntake.JobType;
import com.ssafy.apseogage.simulation.run.application.SimulationJobWorker;
import com.ssafy.apseogage.simulation.run.domain.SimulationJob;
import com.ssafy.apseogage.simulation.run.domain.SimulationResult;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationJobRepository;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationResultRepository;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationRunRepository;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationTimelineRepository;
import com.ssafy.apseogage.simulation.run.support.StubTwinSnapshotPort;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * SIM-02·SIM-03 내부 API 의 HTTP 계약 (docs/api-spec/endpoints/sim.md).
 *
 * <p>{@link SimulationJobIntake}·{@link SimulationJobWorker} 로 실제 Job 을 접수·실행해
 * (SimulationJobWorkerTest 와 같은 패턴) 진짜 저장된 결과를 대상으로 조회 계약을 검증한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"test", "api"})
@Import({PostgresTestSupport.class, StubTwinSnapshotPort.Config.class})
class InternalSimulationResultControllerTest {

	private static final long BUSINESS_ID = 77L;
	private static final long STORE_ID = 42L;
	private static final long OTHER_BUSINESS_ID = 88L;
	private static final String SCENARIO_ID = "scn_01JAV8Q3M7XKPZ9WY2RTBCDEF";
	private static final String SCENARIO_ID_OTHER_BUSINESS = "scn_result_other_business_00001";

	@Autowired private MockMvc mockMvc;
	@Autowired private SimulationJobIntake intake;
	@Autowired private SimulationJobWorker worker;
	@Autowired private SimulationJobRepository jobs;
	@Autowired private SimulationRunRepository runs;
	@Autowired private SimulationResultRepository results;
	@Autowired private SimulationTimelineRepository timelines;
	@Autowired private OutboxEventRepository outbox;
	@Autowired private StubTwinSnapshotPort twins;
	@Autowired private JdbcTemplate jdbc;
	@Autowired private ObjectMapper objectMapper;

	@BeforeEach
	void reset() {
		cleanRunsAndResults();
		jobs.deleteAll();
		outbox.deleteAll();
		twins.reset();
		ScenarioVersionFixture.ensure(jdbc, BUSINESS_ID, STORE_ID, SCENARIO_ID, 7L);
		ScenarioVersionFixture.ensure(jdbc, OTHER_BUSINESS_ID, STORE_ID, SCENARIO_ID_OTHER_BUSINESS, 7L);
	}

	@AfterEach
	void cleanRunsAndResults() {
		timelines.deleteAll();
		results.deleteAll();
		runs.deleteAll();
	}

	private String completedResultId(String key) {
		String jobId = intake.accept(new IntakeCommand(BUSINESS_ID, STORE_ID, SCENARIO_ID, JobType.SIMULATION,
				7L, 18L, Map.of("horizonMonths", 12, "minimumReserve", 500_000), key, "req-" + key,
				null)).jobId();
		worker.dispatch(jobId);
		SimulationJob job = jobs.findByPublicId(jobId).orElseThrow();
		SimulationResult result = results.findByJobId(job.getSimulationJobId()).orElseThrow();
		return result.getPublicId();
	}

	@Test
	@DisplayName("SIM-02 — BASELINE(정책 없음) 결과 조회 시 16개 키가 채워지고 "
			+ "operatingPolicy·goalEvaluation 은 정직하게 없다")
	void reportReturnsTopLevelKeys() throws Exception {
		String resultId = completedResultId("report-ok");

		mockMvc.perform(get("/internal/simulation-results/{resultId}", resultId)
						.param("businessId", String.valueOf(BUSINESS_ID))
						.param("storeId", String.valueOf(STORE_ID)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.resultId").value(resultId))
				// BE-044(OQ-046 ①) — 옛 이름 runType 은 DB run_type 과 혼동을 일으켜 폐기했다.
				.andExpect(jsonPath("$.resultKind").value("FINAL"))
				.andExpect(jsonPath("$.runType").doesNotExist())
				.andExpect(jsonPath("$.basis.engineVersion").isNotEmpty())
				.andExpect(jsonPath("$.basis.twinVersion").value(18))
				.andExpect(jsonPath("$.basis.scenarioVersion").value(7))
				.andExpect(jsonPath("$.verdict.level").isNotEmpty())
				.andExpect(jsonPath("$.summary.endingBalance").isNumber())
				.andExpect(jsonPath("$.dailyRisk.riskBasis.resolution").value("DAILY"))
				.andExpect(jsonPath("$.monthlyRisk.riskBasis.resolution").value("MONTHLY"))
				.andExpect(jsonPath("$.currentMonthBasis.month").isNotEmpty())
				.andExpect(jsonPath("$.historicalActualMonthly").isArray())
				.andExpect(jsonPath("$.scenarioMonthly").isArray())
				.andExpect(jsonPath("$.scenarioMonthly[0].revenue").doesNotExist())
				.andExpect(jsonPath("$.baselineMonthly").isArray())
				// 이 시나리오는 CARD-06 승인분(operatingPolicy) 없이 접수됐다(BASELINE) — 목표 평가·정책은 비어야 정직하다.
				.andExpect(jsonPath("$.operatingPolicy").doesNotExist())
				.andExpect(jsonPath("$.goalEvaluation").doesNotExist())
				// comparisonMetrics 는 정책 유무와 무관하게 항상 채워진다 — 카드 전개(BE-028~033) 전이라
				// 값 자체는 전부 0 이다(§예외상황 1), 그러나 키는 있다.
				.andExpect(jsonPath("$.comparisonMetrics.additionalFinanceCost").value(0))
				.andExpect(jsonPath("$.causeContributions").isArray())
				.andExpect(jsonPath("$.improvementSuggestions").isArray())
				.andExpect(jsonPath("$.dataBasis.limitations").isArray())
				.andExpect(jsonPath("$.dataBasis.limitations", org.hamcrest.Matchers.not(
						org.hamcrest.Matchers.empty())));
	}

	@Test
	@DisplayName("SIM-02 — 없는 resultId 는 404 RESULT_NOT_FOUND")
	void reportNotFound() throws Exception {
		mockMvc.perform(get("/internal/simulation-results/{resultId}", "res_01JAAAAAAAAAAAAAAAAAAAAAAA")
						.param("businessId", String.valueOf(BUSINESS_ID))
						.param("storeId", String.valueOf(STORE_ID)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESULT_NOT_FOUND"));
	}

	@Test
	@DisplayName("SIM-02 — 타 사업장은 결과가 있어도 404 (NFR-007, 정보 은닉)")
	void reportIsolatesOtherBusiness() throws Exception {
		String resultId = completedResultId("report-isolation");

		mockMvc.perform(get("/internal/simulation-results/{resultId}", resultId)
						.param("businessId", String.valueOf(OTHER_BUSINESS_ID))
						.param("storeId", String.valueOf(STORE_ID)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESULT_NOT_FOUND"));
	}

	@Test
	@DisplayName("SIM-03 — 30일 전체 조회는 30개 행이고 각 행이 startingBalance+cashIn-cashOut=endingBalance 를 만족한다")
	void dailyReturnsThirtyDays() throws Exception {
		String resultId = completedResultId("daily-ok");

		var result = mockMvc.perform(get("/internal/simulation-results/{resultId}/daily", resultId)
						.param("businessId", String.valueOf(BUSINESS_ID))
						.param("storeId", String.valueOf(STORE_ID)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.resultId").value(resultId))
				.andExpect(jsonPath("$.granularity").value("DAILY"))
				.andExpect(jsonPath("$.days.length()").value(30))
				.andExpect(jsonPath("$.days[0].confidence").isNotEmpty())
				.andExpect(jsonPath("$.days[0].events").isArray())
				.andReturn();

		JsonNode root =
				objectMapper
						.readTree(result.getResponse().getContentAsString());
		JsonNode days = root.get("days");
		assertThat(days.size()).isEqualTo(30);

		long previousEndingBalance = days.get(0).get("startingBalance").asLong();
		for (int i = 0; i < days.size(); i++) {
			JsonNode day = days.get(i);
			long startingBalance = day.get("startingBalance").asLong();
			long cashIn = day.get("cashIn").asLong();
			long cashOut = day.get("cashOut").asLong();
			long endingBalance = day.get("endingBalance").asLong();

			assertThat(startingBalance).as("day[%d].startingBalance == 전일 endingBalance", i)
					.isEqualTo(previousEndingBalance);
			assertThat(endingBalance).as("day[%d] startingBalance+cashIn-cashOut=endingBalance", i)
					.isEqualTo(startingBalance + cashIn - cashOut);
			previousEndingBalance = endingBalance;
		}
	}

	@Test
	@DisplayName("SIM-03 — from/to 부분 구간은 그 구간(양끝 포함)만 반환한다")
	void dailyFiltersToPartialRange() throws Exception {
		String resultId = completedResultId("daily-partial-range");
		java.time.LocalDate from = StubTwinSnapshotPort.BASE_DATE.plusDays(3);
		java.time.LocalDate to = StubTwinSnapshotPort.BASE_DATE.plusDays(9);

		mockMvc.perform(get("/internal/simulation-results/{resultId}/daily", resultId)
						.param("businessId", String.valueOf(BUSINESS_ID))
						.param("storeId", String.valueOf(STORE_ID))
						.param("from", from.toString())
						.param("to", to.toString()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.days.length()").value(7))
				.andExpect(jsonPath("$.days[0].date").value(from.toString()))
				.andExpect(jsonPath("$.days[6].date").value(to.toString()));
	}

	@Test
	@DisplayName("SIM-03 — 타 사업장은 결과가 있어도 404 (NFR-007, 정보 은닉)")
	void dailyIsolatesOtherBusiness() throws Exception {
		String resultId = completedResultId("daily-isolation");

		mockMvc.perform(get("/internal/simulation-results/{resultId}/daily", resultId)
						.param("businessId", String.valueOf(OTHER_BUSINESS_ID))
						.param("storeId", String.valueOf(STORE_ID)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESULT_NOT_FOUND"));
	}

	@Test
	@DisplayName("SIM-02 — 같은 사업장이어도 storeId 가 다르면 404 (NFR-007)")
	void reportIsolatesOtherStore() throws Exception {
		String resultId = completedResultId("report-other-store");
		long otherStoreId = STORE_ID + 1;

		mockMvc.perform(get("/internal/simulation-results/{resultId}", resultId)
						.param("businessId", String.valueOf(BUSINESS_ID))
						.param("storeId", String.valueOf(otherStoreId)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESULT_NOT_FOUND"));
	}

	@Test
	@DisplayName("SIM-03 — from 만 주고 to 를 생략하면 400 INVALID_DATE_RANGE")
	void dailyRejectsOneSidedRange() throws Exception {
		String resultId = completedResultId("daily-one-sided");

		mockMvc.perform(get("/internal/simulation-results/{resultId}/daily", resultId)
						.param("businessId", String.valueOf(BUSINESS_ID))
						.param("storeId", String.valueOf(STORE_ID))
						.param("from", StubTwinSnapshotPort.BASE_DATE.toString()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"));
	}

	@Test
	@DisplayName("SIM-03 — 저장 범위를 벗어난 from/to 는 400 INVALID_DATE_RANGE")
	void dailyRejectsOutOfRange() throws Exception {
		String resultId = completedResultId("daily-out-of-range");
		String outOfRangeFrom = StubTwinSnapshotPort.BASE_DATE.minusDays(1).toString();
		String outOfRangeTo = StubTwinSnapshotPort.BASE_DATE.plusDays(5).toString();

		mockMvc.perform(get("/internal/simulation-results/{resultId}/daily", resultId)
						.param("businessId", String.valueOf(BUSINESS_ID))
						.param("storeId", String.valueOf(STORE_ID))
						.param("from", outOfRangeFrom)
						.param("to", outOfRangeTo))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"));
	}
}
