package com.ssafy.apseogage.simulation.ai.toolgateway.infrastructure;

import com.ssafy.apseogage.simulation.ai.toolgateway.domain.AiRequestContext;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ReadOnlyTool;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ToolCode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * 요청에 지정된 계획의 계산 결과와 월별 흐름을 읽는다 (FR-AI-005, FR-AI-016).
 *
 * <p><b>이 Tool 이 돌려주는 값이 답변의 금융 정본이다.</b> AI 는 이 숫자를 인용만 하고
 * 다시 계산하지 않는다 (FR-AI-010, CLAUDE.md §7). 상위 계층은 답변의 금액·날짜가
 * 여기 있는 값과 일치하는지 교차검증하고, 다르면 답변을 폐기한다.
 *
 * <p>금액은 모두 <b>원 단위 정수</b>다 (FR-NORM-003).
 */
@Component
public class SimulationResultReadTool implements ReadOnlyTool {

	/**
	 * 조건 4개가 각각 이유를 갖는다.
	 *
	 * <ul>
	 *   <li>{@code business_id} · {@code store_id} — 사업장 격리 (FR-AI-016, NFR-007)
	 *   <li>{@code version_no} · {@code twin_version_no} — 요청에 고정한 기준 버전.
	 *       최신 결과를 조용히 섞지 않는다 (FR-AI-014, AI 경계 가이드 §3.3)
	 *   <li>{@code result_type IN ('FINAL','REEVALUATED')} — PREVIEW 는 저장·비교·알림
	 *       판정에 쓰지 않는다 (BR-016). AI-06 도 Preview 를 설명 대상에서 제외한다.
	 *       BE-044(OQ-046 ②) 결정으로 PREVIEW 행을 만드는 경로가 없어 이 조건은 현재
	 *       걸러낼 행이 없다 — 저장 정책이 바뀌면 다시 쓰인다. 지우지 않는다
	 *   <li>{@code is_representative} — Optimization 후보가 여러 개면 대표 1개만 근거로 쓴다
	 *       (FR-OPT-008)
	 *   <li>{@code run_type <> 'CANDIDATE'} — BE-035 리뷰 H-2. {@code optimization_candidate}
	 *       가 참조하는 후보 결과도 {@code run_type='CANDIDATE'}·{@code result_type='FINAL'}로
	 *       저장된다({@code JdbcOptimizationRunRepository.saveCandidateSimulationResult}) —
	 *       채택되지 않은 가정 배치의 숫자를 "현재 결과"로 설명하지 않도록 명시적으로 제외한다
	 *       (CLAUDE.md §7, BR-013)
	 * </ul>
	 */
	private static final String RESULT_SQL = """
			SELECT r.public_id               AS result_public_id,
			       r.risk_verdict            AS risk_verdict,
			       r.minimum_balance         AS minimum_balance,
			       r.minimum_balance_at      AS minimum_balance_at,
			       r.maximum_shortfall       AS maximum_shortfall,
			       r.safety_margin           AS safety_margin,
			       r.ending_balance          AS ending_balance,
			       r.first_cash_gap_at       AS first_cash_gap_at,
			       r.first_reserve_breach_at AS first_reserve_breach_at,
			       r.cash_gap_recovery_at    AS cash_gap_recovery_at,
			       r.reserve_recovery_at     AS reserve_recovery_at,
			       r.source_synced_at        AS source_synced_at,
			       run.engine_version        AS engine_version,
			       j.twin_version_no         AS twin_version_no,
			       run.simulation_run_id     AS simulation_run_id
			  FROM simulation.scenario s
			  JOIN simulation.scenario_version sv
			    ON sv.scenario_id = s.scenario_id
			  JOIN simulation.simulation_run run
			    ON run.scenario_version_id = sv.scenario_version_id
			  JOIN simulation.simulation_result r
			    ON r.simulation_run_id = run.simulation_run_id
			  JOIN simulation.simulation_job j
			    ON j.simulation_job_id = run.simulation_job_id
			 WHERE s.scenario_id       = :scenarioId
			   AND s.business_id       = :businessId
			   AND s.store_id          = :storeId
			   AND s.deleted_at IS NULL
			   AND sv.version_no       = :scenarioVersion
			   AND j.twin_version_no   = :twinVersion
			   AND run.status          = 'SUCCEEDED'
			   AND run.result_type     IN ('FINAL', 'REEVALUATED')
			   AND run.is_representative = TRUE
			   AND run.run_type        <> 'CANDIDATE'
			 ORDER BY r.created_at DESC
			 LIMIT 1
			""";

	/**
	 * 월 단위만 읽는다. 일 단위(30일 진단)는 이 질의 범위가 아니다 (FR-SIM-003).
	 *
	 * <p>{@code data_type = 'SCENARIO'} — 계획 대비 비교(BASELINE/SCENARIO 병기, S15P21A308-260)
	 * 도입 이후 같은 Run 에 두 계열이 함께 저장된다. dailyRisk 등 다른 AI 컨텍스트가
	 * 계획 결과 하나만 노출하는 것과 같은 이유로, AI 도 계획(SCENARIO) 축만 본다.
	 * 필터가 없으면 같은 달이 두 번 섞여 나가고 동률 정렬 순서가 DB 임의가 된다.
	 */
	private static final String TIMELINE_SQL = """
			SELECT t.period_start     AS period_start,
			       t.period_end       AS period_end,
			       t.cash_in          AS cash_in,
			       t.cash_out         AS cash_out,
			       t.closing_balance  AS closing_balance
			  FROM simulation.simulation_timeline t
			 WHERE t.simulation_run_id = :runId
			   AND t.granularity       = 'MONTHLY'
			   AND t.data_type         = 'SCENARIO'
			 ORDER BY t.period_start
			""";

	private final JdbcClient jdbcClient;

	public SimulationResultReadTool(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	@Override
	public ToolCode code() {
		return ToolCode.SIMULATION_RESULT_READ;
	}

	@Override
	public Map<String, Object> read(AiRequestContext context, Map<String, String> params) {
		if (!context.hasScenario() || !context.basis().hasScenario()) {
			return Map.of();
		}

		Optional<ResultRow> found = jdbcClient.sql(RESULT_SQL)
				.param("scenarioId", context.scenarioId())
				.param("businessId", context.businessId())
				.param("storeId", context.storeId())
				.param("scenarioVersion", context.basis().scenarioVersion())
				.param("twinVersion", context.basis().twinVersion())
				.query((rs, rowNum) -> new ResultRow(
						rs.getLong("simulation_run_id"),
						rs.getString("result_public_id"),
						rs.getString("risk_verdict"),
						rs.getLong("minimum_balance"),
						offsetDateTime(rs, "minimum_balance_at"),
						rs.getLong("maximum_shortfall"),
						rs.getLong("safety_margin"),
						rs.getLong("ending_balance"),
						offsetDateTime(rs, "first_cash_gap_at"),
						offsetDateTime(rs, "first_reserve_breach_at"),
						offsetDateTime(rs, "cash_gap_recovery_at"),
						offsetDateTime(rs, "reserve_recovery_at"),
						offsetDateTime(rs, "source_synced_at"),
						rs.getString("engine_version"),
						rs.getLong("twin_version_no")))
				.optional();

		if (found.isEmpty()) {
			// 기준 버전에 해당하는 확정 결과가 없다. 최신 결과로 대체하지 않는다 —
			// 대체하면 화면과 답변의 기준 시점이 어긋난다.
			return Map.of();
		}

		ResultRow row = found.get();
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("resultId", row.resultPublicId());
		payload.put("riskVerdict", row.riskVerdict());
		payload.put("minimumBalance", row.minimumBalance());
		payload.put("minimumBalanceAt", row.minimumBalanceAt());
		payload.put("maximumShortfall", row.maximumShortfall());
		payload.put("safetyMargin", row.safetyMargin());
		payload.put("endingBalance", row.endingBalance());
		payload.put("firstCashGapAt", row.firstCashGapAt());
		payload.put("firstReserveBreachAt", row.firstReserveBreachAt());
		payload.put("cashGapRecoveryAt", row.cashGapRecoveryAt());
		payload.put("reserveRecoveryAt", row.reserveRecoveryAt());
		payload.put("sourceSyncedAt", row.sourceSyncedAt());
		payload.put("engineVersion", row.engineVersion());
		// 호출자가 기준 버전을 다시 확인할 수 있게 돌려준다 (FR-AI-014).
		payload.put("twinVersion", context.basis().twinVersion());
		payload.put("monthlyTimeline", timeline(row.simulationRunId()));
		return payload;
	}

	private List<Map<String, Object>> timeline(long runId) {
		List<Map<String, Object>> months = new ArrayList<>();
		jdbcClient.sql(TIMELINE_SQL)
				.param("runId", runId)
				.query((rs, rowNum) -> {
					Map<String, Object> month = new LinkedHashMap<>();
					month.put("periodStart", offsetDateTime(rs, "period_start"));
					month.put("periodEnd", offsetDateTime(rs, "period_end"));
					month.put("cashIn", rs.getLong("cash_in"));
					month.put("cashOut", rs.getLong("cash_out"));
					month.put("closingBalance", rs.getLong("closing_balance"));
					return month;
				})
				.list()
				.forEach(months::add);
		return months;
	}

	private static OffsetDateTime offsetDateTime(java.sql.ResultSet rs, String column)
			throws java.sql.SQLException {
		return rs.getObject(column, OffsetDateTime.class);
	}

	/** 조회 결과 한 행. payload 로 옮기기 전 중간 표현이다. */
	private record ResultRow(
			long simulationRunId,
			String resultPublicId,
			String riskVerdict,
			long minimumBalance,
			/**
			 * 최저 잔액을 찍는 시점 ({@code S15P21A308-454}).
			 *
			 * <p>DB 에 있는데 조회하지 않고 있었다. 그래서 "잔액이 언제 가장 낮아?" 에
			 * 답할 근거가 없었고, 모델이 다른 시점을 끌어다 쓰면 교차검증이 폐기했다.
			 */
			OffsetDateTime minimumBalanceAt,
			long maximumShortfall,
			long safetyMargin,
			long endingBalance,
			OffsetDateTime firstCashGapAt,
			OffsetDateTime firstReserveBreachAt,
			OffsetDateTime cashGapRecoveryAt,
			OffsetDateTime reserveRecoveryAt,
			OffsetDateTime sourceSyncedAt,
			String engineVersion,
			/** 공개 버전 번호. {@code simulation_run} 의 내부 PK 가 아니다 (S15P21A308-421). */
			long twinVersionNo) {
	}
}
