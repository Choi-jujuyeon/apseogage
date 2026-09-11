package com.ssafy.apseogage.simulation.ai.explanation;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.simulation.PostgresTestSupport;
import com.ssafy.apseogage.simulation.ai.explanation.application.ResultFactsPort;
import com.ssafy.apseogage.simulation.ai.explanation.domain.CauseContribution;
import com.ssafy.apseogage.simulation.ai.explanation.domain.ResultFacts;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

/**
 * {@code AI-06} 결과 조회 SQL 의 통합 검증 ({@code S15P21A308-421}).
 *
 * <p><b>이 테스트가 없었다.</b> {@code ResultExplanationServiceTest} 는 포트를 람다로
 * 대체하고 {@code ResultExplanationControllerTest} 는 서비스를 mock 으로 두어,
 * <b>SQL 이 한 번도 실행되지 않았다.</b> 그래서 아래 결함이 통과했다.
 *
 * <p>{@code twin_version_id} 라는 같은 이름의 컬럼이 두 테이블에서 다른 번호 체계다.
 *
 * <pre>
 * simulation_job.twin_version_id = 공개 버전 번호 (접수 때 클라이언트가 보낸 값)
 * simulation_run.twin_version_id = Financial 내부 PK (FIN-I01 이 돌려준 값)
 * </pre>
 *
 * <p>처음 구현은 {@code run} 쪽을 읽어 <b>내부 PK 를 공개 응답의 {@code basis.twinVersion}
 * 으로 내보내고 있었다.</b> 화면에 "14번째 기준" 대신 {@code 1400} 이 뜨고, Financial
 * 내부 PK 가 외부로 나간다.
 *
 * <p>그래서 픽스처에서 <b>두 값을 일부러 다르게</b> 둔다. 같은 값이면 결함이 다시 숨는다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestSupport.class)
class ResultExplanationReaderIntegrationTest {

	private static final long BUSINESS_ID = 77L;
	private static final long OTHER_BUSINESS_ID = 99L;
	private static final long STORE_ID = 42L;
	private static final long OTHER_STORE_ID = 43L;

	private static final long SCENARIO_ID = 500L;
	private static final long SCENARIO_VERSION_ID = 600L;
	private static final long VERSION_NO = 5L;
	private static final long USER_ID = 7L;
	private static final long JOB_ID = 700L;
	private static final long RUN_ID = 800L;

	/** {@code simulation_run.twin_version_id} — Financial 내부 PK. 응답에 나가면 안 된다. */
	private static final long TWIN_VERSION_ID = 1400L;

	/** {@code simulation_job.twin_version_id} — 공개 버전 번호. 이 값이 응답에 나가야 한다. */
	private static final long TWIN_VERSION_NO = 14L;

	private static final String RESULT_ID = "res_01JAV8Q3M7XKPZ9WY2RTBCDEFG";
	private static final String PREVIEW_RESULT_ID = "res_01JAV8Q3M7XKPZ9WY2RTBCDEFH";

	private static final OffsetDateTime NOW =
			OffsetDateTime.of(2026, 9, 10, 9, 0, 0, 0, ZoneOffset.ofHours(9));

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private ResultFactsPort reader;

	@BeforeEach
	void fixtures() {
		clean();
		insertScenario();
		insertVersion();
		insertJob(JOB_ID, TWIN_VERSION_NO);
		insertRun(RUN_ID, JOB_ID, TWIN_VERSION_ID, "FINAL");
		insertResult(900L, RUN_ID, RESULT_ID);
	}

	// ────────────────────────────────────────────────────────────

	@Nested
	@DisplayName("Twin 버전 (S15P21A308-421)")
	class TwinVersion {

		@Test
		@DisplayName("응답에 공개 버전 번호가 나간다 — 내부 PK 가 아니다")
		void returnsPublicNumber() {
			ResultFacts facts = found();

			assertThat(facts.basis().twinVersion())
					.as("화면에 1400 이 뜨면 사장님이 읽을 수 없고, Financial 내부 PK 가 새어 나간다")
					.isEqualTo(TWIN_VERSION_NO);
		}

		@Test
		@DisplayName("내부 PK 는 어디에도 담기지 않는다")
		void internalPkIsNotCarried() {
			assertThat(found().basis().twinVersion()).isNotEqualTo(TWIN_VERSION_ID);
		}
	}

	@Nested
	@DisplayName("조회")
	class Lookup {

		@Test
		@DisplayName("저장된 결과의 확정 수치를 읽는다")
		void readsFacts() {
			ResultFacts facts = found();

			assertThat(facts.resultPublicId()).isEqualTo(RESULT_ID);
			assertThat(facts.preview()).isFalse();
			assertThat(facts.minimumBalance()).isEqualTo(-1_240_000L);
			assertThat(facts.maximumShortfall()).isEqualTo(1_240_000L);
			assertThat(facts.safetyMargin()).isEqualTo(-1_740_000L);
			assertThat(facts.basis().engineVersion()).isEqualTo("sim-1.2.0");
			assertThat(facts.basis().scenarioVersion()).isEqualTo(VERSION_NO);
		}

		@Test
		@DisplayName("PREVIEW 결과도 읽어온다 — 404 가 아니라 409 로 답해야 하기 때문이다")
		void previewIsReadNotHidden() {
			insertJob(701L, TWIN_VERSION_NO);
			insertRun(801L, 701L, TWIN_VERSION_ID, "PREVIEW");
			insertResult(901L, 801L, PREVIEW_RESULT_ID);

			Optional<ResultFacts> facts =
					reader.find(BUSINESS_ID, STORE_ID, PREVIEW_RESULT_ID);

			// 조회에서 빼면 "없는 결과"와 구분되지 않는다.
			assertThat(facts).isPresent();
			assertThat(facts.get().preview()).isTrue();
		}

		@Test
		@DisplayName("생산자가 없는 원인·가정은 빈 값이다 — 500 이 아니다 (OQ-032)")
		void absentJsonColumnsAreEmpty() {
			ResultFacts facts = found();

			assertThat(facts.causes()).isEmpty();
			assertThat(facts.basis().assumptions()).isEmpty();
			assertThat(facts.causesUnavailable()).isTrue();
		}

		@Test
		@DisplayName("BE-025 — cause_contributions 문서화된 4키(cardId·label·impactAmount·share)를 "
				+ "정확히 그 이름으로 읽는다 (Spec §테스트 기준 9)")
		void readsDocumentedCauseContributionsShape() {
			// 이 테스트는 <b>고정된 JSON 형태를 Reader 가 정확히 읽는지</b>만 확인한다 —
			// SimulationJobWorker#buildCauseContributionsJson 의 실제 직렬화 결과를 거치는
			// 진짜 왕복(키 이름이 바뀌면 실패하는 테스트)은
			// {@code SimulationJobWorkerCauseContributionsRoundTripTest} 가 한다
			// (REVIEW HIGH-2a, 2026-09-11 재검토 — 이 테스트는 손으로 쓴 JSON 을 쓰므로
			// Worker 쪽 키 변경을 잡지 못한다는 지적을 받았다).
			insertJob(702L, TWIN_VERSION_NO);
			insertRun(802L, 702L, TWIN_VERSION_ID, "FINAL");
			String resultId = "res_01JAV8Q3M7XKPZ9WY2RTBCDEFJ";
			String causeContributionsJson = """
					[{"cardId":"card_01","label":"광고","impactAmount":-700000,"share":0.4100}]
					""";
			insertResultWithCauses(902L, 802L, resultId, causeContributionsJson);

			ResultFacts facts = reader.find(BUSINESS_ID, STORE_ID, resultId).orElseThrow();

			assertThat(facts.causesUnavailable()).isFalse();
			assertThat(facts.causes()).hasSize(1);
			CauseContribution cause = facts.causes().get(0);
			assertThat(cause.cardPublicId()).isEqualTo("card_01");
			assertThat(cause.label()).isEqualTo("광고");
			assertThat(cause.impactAmount()).isEqualTo(-700_000L);
			assertThat(cause.share()).isEqualByComparingTo(new BigDecimal("0.41"));
		}
	}

	@Nested
	@DisplayName("격리 (NFR-007)")
	class Isolation {

		@Test
		@DisplayName("다른 사업장은 읽히지 않는다")
		void otherBusiness() {
			assertThat(reader.find(OTHER_BUSINESS_ID, STORE_ID, RESULT_ID)).isEmpty();
		}

		@Test
		@DisplayName("다른 매장은 읽히지 않는다")
		void otherStore() {
			assertThat(reader.find(BUSINESS_ID, OTHER_STORE_ID, RESULT_ID)).isEmpty();
		}

		@Test
		@DisplayName("없는 결과는 빈 값이다")
		void unknownResult() {
			assertThat(reader.find(BUSINESS_ID, STORE_ID, "res_00000000000000000000000000"))
					.isEmpty();
		}
	}

	// ────────────────────────────────────────────────────────────

	private ResultFacts found() {
		return reader.find(BUSINESS_ID, STORE_ID, RESULT_ID).orElseThrow();
	}

	private void clean() {
		jdbc.sql("DELETE FROM simulation.simulation_result").update();
		jdbc.sql("DELETE FROM simulation.simulation_run").update();
		jdbc.sql("DELETE FROM simulation.simulation_job").update();
		jdbc.sql("DELETE FROM simulation.scenario_version").update();
		jdbc.sql("DELETE FROM simulation.scenario").update();
	}

	private void insertScenario() {
		jdbc.sql("""
				INSERT INTO simulation.scenario
				  (scenario_id, business_id, created_by_user_id, name, status,
				   created_at, updated_at, store_id, public_id)
				VALUES (:id, :businessId, :userId, '겨울 확장 계획', 'SAVED',
				        :now, :now, :storeId, 'scn_test-1')
				""")
				.param("id", SCENARIO_ID).param("businessId", BUSINESS_ID)
				.param("userId", USER_ID)
				.param("storeId", STORE_ID).param("now", NOW)
				.update();
	}

	private void insertVersion() {
		jdbc.sql("""
				INSERT INTO simulation.scenario_version
				  (scenario_version_id, scenario_id, base_twin_version_id, version_no,
				   operation_mode, created_at, created_by_user_id)
				VALUES (:id, :scenarioId, :twinVersionId, :versionNo, 'BALANCED', :now, :userId)
				""")
				.param("id", SCENARIO_VERSION_ID).param("scenarioId", SCENARIO_ID)
				.param("twinVersionId", TWIN_VERSION_ID)
				.param("versionNo", VERSION_NO).param("now", NOW)
				.param("userId", USER_ID)
				.update();
	}

	private void insertJob(long jobId, long twinVersionNo) {
		jdbc.sql("""
				INSERT INTO simulation.simulation_job
				  (simulation_job_id, business_id, store_id, scenario_version_id,
				   job_type, trigger_type, status, progress_percent, retry_count, max_retries,
				   requested_at, created_at, updated_at,
				   generated_candidate_count, evaluated_candidate_count, valid_candidate_count,
				   public_id, operation_scope,
				   scenario_public_id, scenario_version_no, twin_version_no)
				VALUES (:id, :businessId, :storeId, :versionId,
				        'SIMULATION', 'USER_REQUESTED', 'SUCCEEDED', 100, 0, 3,
				        :now, :now, :now, 1, 1, 1, :publicId, 'SIMULATION',
				        'scn_test-1', :versionNo, :twinVersionNo)
				""")
				.param("id", jobId).param("businessId", BUSINESS_ID)
				.param("storeId", STORE_ID).param("versionId", SCENARIO_VERSION_ID)
				.param("now", NOW).param("publicId", "job_" + jobId)
				.param("versionNo", VERSION_NO)
				// 공개 번호다. 아래 Run 의 내부 PK 와 다른 값이어야 한다.
				.param("twinVersionNo", twinVersionNo)
				.update();
	}

	private void insertRun(long runId, long jobId, long twinVersionId, String resultType) {
		jdbc.sql("""
				INSERT INTO simulation.simulation_run
				  (simulation_run_id, twin_version_id, simulation_job_id, scenario_version_id,
				   run_type, result_type, engine_version, status, input_snapshot,
				   created_at, is_representative, public_id)
				VALUES (:id, :twinVersionId, :jobId, :versionId,
				        'SCENARIO', :resultType, 'sim-1.2.0', 'SUCCEEDED', CAST('{}' AS JSONB),
				        :now, TRUE, :publicId)
				""")
				.param("id", runId).param("twinVersionId", twinVersionId)
				.param("jobId", jobId).param("versionId", SCENARIO_VERSION_ID)
				.param("resultType", resultType).param("now", NOW)
				.param("publicId", "bsl_test-" + runId)
				.update();
	}

	private void insertResult(long resultId, long runId, String publicId) {
		// 스키마가 세 불변식을 강제한다. 하나라도 어기면 INSERT 가 거절된다 —
		// 그래서 임의 값을 넣지 않고 전부 유도한다. 테스트 데이터가 스스로 모순되면
		// 무엇을 검증하는지 알 수 없다.
		//
		//   simulation_result_shortfall_ck     : maximum_shortfall = GREATEST(0, -minimum_balance)
		//   simulation_result_safety_margin_ck : safety_margin = minimum_balance - effective_reserve_amount
		//   simulation_result_reserve_ck       : effective_reserve_amount >= 0
		long minimumBalance = -1_240_000L;                          // 최저 잔액
		long maximumShortfall = Math.max(0L, -minimumBalance);      // → 1,240,000
		long effectiveReserve = 500_000L;                           // 적용한 최소 유지 잔액
		long safetyMargin = minimumBalance - effectiveReserve;      // → -1,740,000

		jdbc.sql("""
				INSERT INTO simulation.simulation_result
				  (simulation_result_id, simulation_run_id, minimum_balance, maximum_shortfall,
				   safety_margin, ending_balance, created_at, risk_verdict, public_id,
				   base_month, effective_reserve_amount, source_synced_at)
				VALUES (:id, :runId, :minimumBalance, :maximumShortfall,
				        :safetyMargin, 2100000, :now, 'AT_RISK', :publicId,
				        :baseMonth, :effectiveReserve, :now)
				""")
				.param("id", resultId).param("runId", runId)
				.param("minimumBalance", minimumBalance)
				.param("maximumShortfall", maximumShortfall)
				.param("safetyMargin", safetyMargin)
				.param("now", NOW).param("publicId", publicId)
				.param("baseMonth", NOW.atZoneSameInstant(ZoneId.of("Asia/Seoul"))
						.toLocalDate().withDayOfMonth(1))
						.param("effectiveReserve", effectiveReserve)
				.update();
	}

	/** {@link #insertResult}와 같지만 {@code cause_contributions} 를 함께 저장한다 (BE-025). */
	private void insertResultWithCauses(long resultId, long runId, String publicId, String causeContributionsJson) {
		long minimumBalance = -1_240_000L;
		long maximumShortfall = Math.max(0L, -minimumBalance);
		long effectiveReserve = 500_000L;
		long safetyMargin = minimumBalance - effectiveReserve;

		jdbc.sql("""
				INSERT INTO simulation.simulation_result
				  (simulation_result_id, simulation_run_id, minimum_balance, maximum_shortfall,
				   safety_margin, ending_balance, created_at, risk_verdict, public_id,
				   base_month, effective_reserve_amount, source_synced_at, cause_contributions)
				VALUES (:id, :runId, :minimumBalance, :maximumShortfall,
				        :safetyMargin, 2100000, :now, 'AT_RISK', :publicId,
				        :baseMonth, :effectiveReserve, :now, CAST(:causes AS JSONB))
				""")
				.param("id", resultId).param("runId", runId)
				.param("minimumBalance", minimumBalance)
				.param("maximumShortfall", maximumShortfall)
				.param("safetyMargin", safetyMargin)
				.param("now", NOW).param("publicId", publicId)
				.param("baseMonth", NOW.atZoneSameInstant(ZoneId.of("Asia/Seoul"))
						.toLocalDate().withDayOfMonth(1))
						.param("effectiveReserve", effectiveReserve)
						.param("causes", causeContributionsJson)
				.update();
	}
}
