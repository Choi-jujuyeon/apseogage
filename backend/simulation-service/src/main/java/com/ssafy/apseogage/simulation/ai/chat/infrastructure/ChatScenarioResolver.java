package com.ssafy.apseogage.simulation.ai.chat.infrastructure;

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
	 */
	private static final String SQL = """
			SELECT s.scenario_id  AS scenario_id,
			       MAX(sv.version_no) AS version_no
			  FROM simulation.scenario s
			  JOIN simulation.scenario_version sv
			    ON sv.scenario_id = s.scenario_id
			 WHERE s.public_id   = :publicId
			   AND s.business_id = :businessId
			   AND s.store_id    = :storeId
			 GROUP BY s.scenario_id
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
						rs.getLong("scenario_id"), rs.getLong("version_no")))
				.optional();
	}

	/**
	 * 찾은 계획.
	 *
	 * @param scenarioId 내부 PK. <b>응답에 담지 않는다</b> (API 공통규약 §5)
	 * @param versionNo  최신 버전 번호
	 */
	public record Resolved(long scenarioId, long versionNo) {
	}
}
