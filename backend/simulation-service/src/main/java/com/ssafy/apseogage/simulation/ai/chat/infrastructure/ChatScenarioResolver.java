package com.ssafy.apseogage.simulation.ai.chat.infrastructure;

import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * 공개 계획 ID 를 내부 PK 와 버전으로 바꾼다.
 *
 * <p><b>사업장·매장 조건이 SQL 에 함께 들어간다.</b> {@code public_id} 만으로 조회하면
 * 다른 사업장의 계획도 나온다. DB 계정 권한은 스키마 단위라 그걸 막지 못한다 —
 * 격리는 이 WHERE 절이 한다 ({@code FR-AI-016}, {@code NFR-007}).
 *
 * <p>{@code simulation} 스키마는 이 서비스가 소유하므로 직접 조회가 정상 경로다
 * (CLAUDE.md §6).
 */
@Component
public class ChatScenarioResolver {

	/**
	 * 최신 계획 버전을 함께 읽는다.
	 *
	 * <p>Tool 은 {@code scenario_version.version_no} 로 조회하므로 버전 번호가 필요하다.
	 * 여기서 고정해 두면 요청 처리 중에 새 버전이 저장돼도 답변의 근거가 흔들리지 않는다
	 * ({@code FR-AI-014}).
	 *
	 * <p><b>{@code MAX(version_no)} + {@code GROUP BY} 를 쓰지 않는다.</b> 그러면 최신
	 * 버전 <i>번호</i> 는 얻지만 <b>그 행의 다른 컬럼</b>({@code base_twin_version_id} ·
	 * {@code created_at})은 얻을 수 없다 — 집계에 묶이지 않은 컬럼이라 어느 행의 값인지
	 * 정해지지 않는다. {@code AI-14} 가 {@code stale} 을 판정하려면 <b>최신 버전이 딛고 선
	 * Twin</b> 이어야 하므로 행 자체를 골라야 한다.
	 */
	private static final String SQL = """
			SELECT s.scenario_id           AS scenario_id,
			       s.name                  AS scenario_name,
			       sv.version_no           AS version_no,
			       sv.base_twin_version_id AS base_twin_version_id,
			       sv.created_at           AS created_at
			  FROM simulation.scenario s
			  JOIN simulation.scenario_version sv
			    ON sv.scenario_id = s.scenario_id
			 WHERE s.public_id   = :publicId
			   AND s.business_id = :businessId
			   AND s.store_id    = :storeId
			   AND s.deleted_at IS NULL
			 ORDER BY sv.version_no DESC
			 LIMIT 1
			""";

	private final JdbcClient jdbcClient;

	public ChatScenarioResolver(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	/**
	 * 계획을 찾는다.
	 *
	 * @return 없거나 이 사업장·매장의 것이 아니면 {@link Optional#empty()}.
	 *         호출자가 {@code 404} 로 바꾼다 — {@code 403} 을 쓰지 않는다
	 */
	public Optional<Resolved> resolve(long businessId, long storeId, String publicId) {
		if (publicId == null || publicId.isBlank()) {
			return Optional.empty();
		}

		return jdbcClient.sql(SQL)
				.param("publicId", publicId.trim())
				.param("businessId", businessId)
				.param("storeId", storeId)
				.query((rs, rowNum) -> new Resolved(
						rs.getLong("scenario_id"),
						rs.getString("scenario_name"),
						rs.getLong("version_no"),
						(Long) rs.getObject("base_twin_version_id"),
						rs.getObject("created_at", OffsetDateTime.class)))
				.optional();
	}

	/**
	 * 찾은 계획.
	 *
	 * @param scenarioId        내부 PK. <b>응답에 담지 않는다</b> (API 공통규약 §5)
	 * @param name              계획 이름. {@code AI-14} 가 화면에 보여 준다
	 * @param versionNo         최신 버전 번호
	 * @param baseTwinVersionId 그 버전이 계산에 쓴 Twin 의 <b>내부 PK</b>.
	 *                          번호가 아니라 PK 인 것이 {@code OQ-014} 의 잔여물이다 —
	 *                          {@code FIN-I04} 가 번호로 바꿔 준다
	 * @param createdAt         버전 생성 시각. {@code capabilities[].asOf}(PLAN)로 쓴다
	 */
	public record Resolved(
			long scenarioId,
			String name,
			long versionNo,
			Long baseTwinVersionId,
			OffsetDateTime createdAt) {
	}
}
