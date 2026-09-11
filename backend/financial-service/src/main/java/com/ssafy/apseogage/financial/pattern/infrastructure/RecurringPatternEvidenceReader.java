package com.ssafy.apseogage.financial.pattern.infrastructure;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 후보 목록이 <b>다른 기능의 테이블</b>에서 읽어야 하는 것 두 가지.
 *
 * <ul>
 *   <li>근거 거래 — {@code recurring_pattern_event} ⋈ {@code cash_flow_event} (FR-NORM-005)
 *   <li>반영된 Twin 버전 — {@code financial_twin_pattern} ⋈ {@code financial_twin_version}
 * </ul>
 *
 * <h2>왜 Entity 가 아니라 JDBC 인가</h2>
 * {@code cash_flow_event} 와 {@code financial_twin_*} 은 이 기능({@code pattern/})의 테이블이
 * 아니다. 정규화·Twin 기능이 소유한다. 여기서 그 테이블의 {@code @Entity} 를 만들면 두
 * 기능이 같은 테이블을 서로 다른 매핑으로 보게 되고, 한쪽이 컬럼을 바꾸면 다른 쪽이
 * {@code ddl-auto: validate} 에서 깨진다. 읽기 전용 조회는 필요한 컬럼만 SQL 로 가져온다.
 *
 * <p>같은 스키마({@code financial}) 안이므로 CLAUDE.md §6 의 경계 안이다.
 *
 * <p>{@code TIMESTAMPTZ} 는 {@code getObject(…, OffsetDateTime.class)} 로 명시해 받는다 —
 * 드라이버 기본 매핑에 기대면 컬럼 타입이 바뀌었을 때 조용히 다른 타입이 온다.
 */
@Component
public class RecurringPatternEvidenceReader {

	private final JdbcTemplate jdbc;

	public RecurringPatternEvidenceReader(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * 근거 거래 한 건. {@code occurredAt} 은 {@code cash_flow_event.occurred_at} 이 비어 있으면
	 * {@code null} 이다 — 탐지는 발생일이 있는 거래만 쓰지만 컬럼은 {@code NULL} 허용이다.
	 */
	public record EvidenceRow(long recurringPatternId, String transactionId, OffsetDateTime occurredAt, long amount) {
	}

	/**
	 * 여러 후보의 근거 거래를 한 번에 읽어 후보별로 묶는다. 목록 한 페이지에 후보 20개면
	 * 쿼리 20번이 아니라 1번이다.
	 *
	 * <p>후보 안에서는 <b>발생일 내림차순</b>이다 — 계약 예시가 최근 거래를 먼저 둔다.
	 * 같은 시각이면 식별자 내림차순으로 고정해 순서를 재현 가능하게 한다 (FR-NORM-004).
	 *
	 * @return 후보 ID → 근거 목록. 근거가 없는 후보는 키가 없다
	 */
	public Map<Long, List<EvidenceRow>> evidenceByPattern(Collection<Long> patternIds) {
		if (patternIds.isEmpty()) {
			return Map.of();
		}
		String placeholders = patternIds.stream().map(id -> "?").collect(Collectors.joining(","));
		List<EvidenceRow> rows = jdbc.query("""
				SELECT e.recurring_pattern_id, c.public_id, c.occurred_at, c.amount
				  FROM financial.recurring_pattern_event e
				  JOIN financial.cash_flow_event c ON c.cash_flow_event_id = e.cash_flow_event_id
				 WHERE e.recurring_pattern_id IN (%s)
				 ORDER BY e.recurring_pattern_id, c.occurred_at DESC NULLS LAST, c.cash_flow_event_id DESC
				""".formatted(placeholders),
				(rs, i) -> new EvidenceRow(
						rs.getLong("recurring_pattern_id"),
						rs.getString("public_id"),
						rs.getObject("occurred_at", OffsetDateTime.class),
						rs.getLong("amount")),
				patternIds.toArray());

		// TreeMap — 호출자가 순회할 때 후보 순서가 실행마다 흔들리지 않게 한다.
		return rows.stream().collect(Collectors.groupingBy(
				EvidenceRow::recurringPatternId, TreeMap::new, Collectors.toList()));
	}

	/**
	 * 후보가 반영된 <b>가장 최근</b> Twin 버전 번호. 미반영이면 비어 있다.
	 *
	 * <p>{@code financial_twin_pattern.source_recurring_pattern_id} 가 이 후보를 가리키는
	 * 행 중 {@code version_no} 최대값이다. 컬럼으로 저장하지 않고 조인한다 — 저장하면
	 * Twin 이 다시 만들어질 때마다 이 테이블도 갱신해야 한다.
	 */
	public Map<Long, Long> reflectedTwinVersionByPattern(Collection<Long> patternIds) {
		if (patternIds.isEmpty()) {
			return Map.of();
		}
		String placeholders = patternIds.stream().map(id -> "?").collect(Collectors.joining(","));
		Map<Long, Long> result = new TreeMap<>();
		jdbc.query("""
				SELECT tp.source_recurring_pattern_id, max(tv.version_no) AS version_no
				  FROM financial.financial_twin_pattern tp
				  JOIN financial.financial_twin_version tv ON tv.twin_version_id = tp.twin_version_id
				 WHERE tp.source_recurring_pattern_id IN (%s)
				 GROUP BY tp.source_recurring_pattern_id
				""".formatted(placeholders),
				rs -> {
					result.put(rs.getLong("source_recurring_pattern_id"), rs.getLong("version_no"));
				},
				patternIds.toArray());
		return result;
	}

	/** 단건 편의 메서드. */
	public Optional<Long> reflectedTwinVersion(long patternId) {
		return Optional.ofNullable(reflectedTwinVersionByPattern(List.of(patternId)).get(patternId));
	}
}
