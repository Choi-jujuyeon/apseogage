package com.ssafy.apseogage.simulation.ai.explanation.infrastructure;

import com.ssafy.apseogage.simulation.ai.explanation.application.ResultFactsPort;
import com.ssafy.apseogage.simulation.ai.explanation.domain.CauseContribution;
import com.ssafy.apseogage.simulation.ai.explanation.domain.ExplanationBasis;
import com.ssafy.apseogage.simulation.ai.explanation.domain.ResultFacts;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 저장된 시뮬레이션 결과를 읽는다 ({@code AI-06}).
 *
 * <p><b>SELECT 만 한다.</b> {@code simulation} 스키마는 이 서비스가 소유하므로 직접
 * 조회한다. JPA Entity 를 쓰지 않고 {@link JdbcClient} 로 필요한 컬럼만 고르는 것은
 * {@code ScenarioReadTool}·{@code SimulationResultReadTool} 과 같은 방식이다 —
 * 설명에 쓰지 않는 컬럼까지 읽어오면 Safe Context 에 실수로 흘러들 여지가 생긴다.
 *
 * <p><b>범위를 {@code WHERE} 에 넣는다.</b> 조회한 뒤 사업장을 비교하지 않는다.
 * 비교를 빠뜨리면 남의 데이터가 나가지만, 조건에 있으면 빠뜨릴 수 없다 ({@code NFR-007}).
 */
@Repository
public class ResultExplanationReader implements ResultFactsPort {

	private static final Logger log = LoggerFactory.getLogger(ResultExplanationReader.class);

	/** 전 구간 KST 다 (컬럼 TIMESTAMPTZ · PostgreSQL · JVM · 컨테이너가 일치). */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	/**
	 * {@code PREVIEW} 도 함께 읽는다.
	 *
	 * <p>제외하면 Preview 결과가 {@code 404} 가 되어 "없는 결과"와 구분되지 않는다.
	 * 계약은 {@code 409} 로 <b>왜</b> 설명할 수 없는지 알려주라고 한다. 그래서 읽어와서
	 * 서비스가 판정한다.
	 *
	 * <p>{@code is_representative} 를 걸지 않는 이유도 같다 — 사용자가 특정 결과 ID 를
	 * 지목했으므로 대표 여부는 조회 조건이 아니다.
	 */
	private static final String SQL = """
			SELECT r.public_id               AS result_public_id,
			       r.risk_verdict            AS risk_verdict,
			       r.minimum_balance         AS minimum_balance,
			       r.minimum_balance_at      AS minimum_balance_at,
			       r.maximum_shortfall       AS maximum_shortfall,
			       r.safety_margin           AS safety_margin,
			       r.ending_balance          AS ending_balance,
			       r.first_cash_gap_at       AS first_cash_gap_at,
			       r.cash_gap_recovery_at    AS cash_gap_recovery_at,
			       r.first_reserve_breach_at AS first_reserve_breach_at,
			       r.reserve_recovery_at     AS reserve_recovery_at,
			       r.source_synced_at        AS source_synced_at,
			       r.base_month              AS base_month,
			       r.cause_contributions     AS cause_contributions,
			       r.assumption_snapshot     AS assumption_snapshot,
			       run.result_type           AS result_type,
			       run.engine_version        AS engine_version,
			       j.twin_version_no         AS twin_version_no,
			       sv.version_no             AS scenario_version_no
			  FROM simulation.simulation_result r
			  JOIN simulation.simulation_run run
			    ON run.simulation_run_id = r.simulation_run_id
			  JOIN simulation.simulation_job j
			    ON j.simulation_job_id = run.simulation_job_id
			  LEFT JOIN simulation.scenario_version sv
			    ON sv.scenario_version_id = run.scenario_version_id
			  LEFT JOIN simulation.scenario s
			    ON s.scenario_id = sv.scenario_id
			 WHERE r.public_id  = :resultPublicId
			   AND s.business_id = :businessId
			   AND s.store_id    = :storeId
			""";

	private final JdbcClient jdbcClient;
	private final ObjectMapper objectMapper;

	public ResultExplanationReader(JdbcClient jdbcClient, ObjectMapper objectMapper) {
		this.jdbcClient = jdbcClient;
		this.objectMapper = objectMapper;
	}

	@Override
	public Optional<ResultFacts> find(long businessId, long storeId, String resultPublicId) {
		return jdbcClient.sql(SQL)
				.param("resultPublicId", resultPublicId)
				.param("businessId", businessId)
				.param("storeId", storeId)
				.query(this::map)
				.optional();
	}

	private ResultFacts map(ResultSet rs, int rowNum) throws SQLException {
		ExplanationBasis basis = new ExplanationBasis(
				rs.getLong("twin_version_no"),
				(Long) rs.getObject("scenario_version_no"),
				rs.getString("engine_version"),
				offsetDateTime(rs.getTimestamp("source_synced_at")),
				assumptions(rs.getString("assumption_snapshot")));

		return new ResultFacts(
				rs.getString("result_public_id"),
				"PREVIEW".equals(rs.getString("result_type")),
				rs.getString("risk_verdict"),
				rs.getLong("minimum_balance"),
				localDate(rs.getTimestamp("minimum_balance_at")),
				rs.getLong("maximum_shortfall"),
				rs.getLong("safety_margin"),
				rs.getLong("ending_balance"),
				localDate(rs.getTimestamp("first_cash_gap_at")),
				localDate(rs.getTimestamp("cash_gap_recovery_at")),
				localDate(rs.getTimestamp("first_reserve_breach_at")),
				localDate(rs.getTimestamp("reserve_recovery_at")),
				rs.getObject("base_month", LocalDate.class),
				basis,
				causes(rs.getString("cause_contributions")));
	}

	private static LocalDate localDate(Timestamp ts) {
		return ts == null ? null : ts.toInstant().atZone(KST).toLocalDate();
	}

	private static OffsetDateTime offsetDateTime(Timestamp ts) {
		return ts == null ? null : ts.toInstant().atZone(KST).toOffsetDateTime();
	}

	/**
	 * 원인 기여도 ({@code OQ-032}).
	 *
	 * <p><b>지금은 항상 빈 목록이다</b> — 이 컬럼에 쓰는 코드가 없다. 생산자는
	 * {@code BE-025}(원인 기여도 계산)이고 착수 전이다. 읽는 자리를 미리 두는 이유는
	 * 그 작업이 들어왔을 때 이 파일을 다시 손대지 않기 위해서다.
	 *
	 * <p><b>파싱에 실패해도 예외를 던지지 않는다.</b> 원인은 설명의 한 구획일 뿐이고,
	 * 그것 때문에 {@code when}·{@code howMuch} 까지 못 보여줄 이유가 없다
	 * ({@code FR-AI-013}). 형태가 예상과 다르면 빈 목록으로 두고 경고만 남긴다.
	 */
	private List<CauseContribution> causes(String json) {
		if (json == null || json.isBlank()) {
			return List.of();
		}
		try {
			JsonNode root = objectMapper.readTree(json);
			if (!root.isArray()) {
				log.warn("cause_contributions 가 배열이 아니다. 원인을 비운다.");
				return List.of();
			}

			List<CauseContribution> out = new ArrayList<>(root.size());
			for (JsonNode node : root) {
				String label = node.path("label").asText(null);
				if (label == null || label.isBlank()) {
					// 이름 없는 원인은 화면에 쓸 수 없다.
					continue;
				}
				out.add(new CauseContribution(
						node.path("cardId").asText(null),
						label,
						node.path("impactAmount").asLong(),
						new BigDecimal(node.path("share").asText("0"))));
			}
			return List.copyOf(out);

		} catch (RuntimeException e) {
			// Jackson 3 의 파싱 예외는 unchecked 다. 값 자체는 로그에 남기지 않는다
			// (NFR-034) — 형태만 알린다.
			log.warn("cause_contributions 를 읽지 못했다. 원인을 비운다. cause={}",
					e.getClass().getSimpleName());
			return List.of();
		}
	}

	/**
	 * 적용된 가정 ({@code FR-AI-014}).
	 *
	 * <p>원인과 같은 이유로 지금은 항상 비어 있다 ({@code OQ-032}).
	 * {@code assumption_snapshot} 은 {@code operatingPolicy} 등 여러 키를 담는
	 * 객체이므로, 화면에 나갈 문구는 {@code assumptions} 배열에서만 읽는다.
	 */
	private List<String> assumptions(String json) {
		if (json == null || json.isBlank()) {
			return List.of();
		}
		try {
			JsonNode list = objectMapper.readTree(json).path("assumptions");
			if (!list.isArray()) {
				return List.of();
			}
			List<String> out = new ArrayList<>(list.size());
			list.forEach(node -> {
				String text = node.asText(null);
				if (text != null && !text.isBlank()) {
					out.add(text);
				}
			});
			return List.copyOf(out);

		} catch (RuntimeException e) {
			log.warn("assumption_snapshot 을 읽지 못했다. 가정을 비운다. cause={}",
					e.getClass().getSimpleName());
			return List.of();
		}
	}
}
