package com.ssafy.apseogage.financial.twin.infrastructure;

import com.ssafy.apseogage.financial.twin.domain.TwinScope;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * {@code financial_twin} · {@code financial_twin_version} · {@code financial_twin_cash_flow}
 * 적재 (BE-018 · FR-TWIN-001~003).
 *
 * <h2>이 서비스에서 Twin 을 만드는 유일한 자리다</h2>
 * 지금까지 세 테이블에 INSERT 하는 운영 코드가 없었다 — 테스트 픽스처만 있었다.
 * 읽는 쪽은 넷이나 있는데({@code TwinVersionResolver}·{@code FinancialContextReader}·
 * {@code TwinBasisReader}·{@code TwinReadTool}) 전부 빈 테이블을 보고 있었고, 그것이
 * OI-045 가 가리킨 상태다.
 *
 * <h2>멱등은 DB 가 막는다</h2>
 * Twin 행은 {@code ON CONFLICT DO NOTHING} 으로 만든다. 심판은 V12 의 부분 유니크 둘이다 —
 * 매장 Twin 은 {@code financial_twin_store_uq}, 공용 Twin 은
 * {@code financial_twin_business_uq}. 조회해서 없으면 INSERT 하는 방식은 쓰지 않는다.
 * 두 호출이 동시에 들어오면 두 조회가 모두 "없음" 을 본다.
 *
 * <p>버전 번호는 {@code MAX(version_no) + 1} 이고 동시 채번은
 * {@code financial_twin_version_version_uq (financial_twin_id, version_no)} 가 막는다.
 * 진 쪽은 제약 위반을 받는다 — 조용히 덮어쓰지 않는다.
 */
@Repository
public class TwinRepository {

	private final JdbcClient jdbcClient;

	public TwinRepository(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	/**
	 * 범위에 해당하는 Twin 행을 확보한다. 이미 있으면 그것을 쓴다.
	 *
	 * <p>{@code ON CONFLICT} 대상을 인덱스 이름이 아니라 <b>조건부 식</b>으로 적는다.
	 * 부분 유니크라 컬럼 목록만으로는 어느 인덱스인지 정해지지 않기 때문이다.
	 * 매장 여부에 따라 두 문장이 갈린다.
	 */
	public long ensureTwin(TwinScope scope, Instant now) {
		OffsetDateTime at = now.atOffset(ZoneOffset.UTC);
		String sql = scope.isShared()
				? """
					INSERT INTO financial.financial_twin (business_id, store_id, created_at, updated_at)
					VALUES (:businessId, NULL, :now, :now)
					ON CONFLICT (business_id) WHERE store_id IS NULL DO NOTHING
					"""
				: """
					INSERT INTO financial.financial_twin (business_id, store_id, created_at, updated_at)
					VALUES (:businessId, :storeId, :now, :now)
					ON CONFLICT (store_id) WHERE store_id IS NOT NULL DO NOTHING
					""";
		var insert = jdbcClient.sql(sql).param("businessId", scope.businessId()).param("now", at);
		if (!scope.isShared()) {
			insert = insert.param("storeId", scope.storeId());
		}
		insert.update();
		return findTwinId(scope).orElseThrow(
				() -> new IllegalStateException("Twin 행을 만들지도 찾지도 못했다 businessId=" + scope.businessId()));
	}

	/**
	 * 범위에 정확히 일치하는 Twin 을 찾는다.
	 *
	 * <p>{@code IS NOT DISTINCT FROM} 이라 {@code storeId} 가 {@code null} 이면 공용
	 * Twin 을 찾는다. {@code = } 로 두면 {@code NULL = NULL} 이 참이 아니라 공용 Twin 을
	 * 조용히 못 찾는다 (OI-040).
	 */
	public Optional<Long> findTwinId(TwinScope scope) {
		return jdbcClient.sql("""
				SELECT financial_twin_id
				  FROM financial.financial_twin
				 WHERE business_id = :businessId
				   AND store_id IS NOT DISTINCT FROM CAST(:storeId AS BIGINT)
				""")
				.param("businessId", scope.businessId())
				.param("storeId", scope.storeId())
				.query(Long.class)
				.optional();
	}

	/** 다음 버전 번호. 첫 버전은 1 이다. */
	public long nextVersionNo(long financialTwinId) {
		Long max = jdbcClient.sql("""
				SELECT COALESCE(MAX(version_no), 0)
				  FROM financial.financial_twin_version
				 WHERE financial_twin_id = :twinId
				""")
				.param("twinId", financialTwinId)
				.query(Long.class)
				.single();
		return max + 1;
	}

	/** 버전 1행을 만들고 내부 PK 를 돌려준다. */
	public long insertVersion(NewTwinVersion v) {
		jdbcClient.sql("""
				INSERT INTO financial.financial_twin_version (
				    financial_twin_id, version_no, as_of_at, data_start_at, data_end_at,
				    current_cash_balance, debt_balance, confidence_level, data_coverage_days,
				    generation_reason, source_synced_at, created_at,
				    unclassified_transaction_count, unmatched_settlement_count, public_id)
				VALUES (
				    :twinId, :versionNo, :asOf, :dataStart, :dataEnd,
				    :cash, :debt, :confidence, :coverageDays,
				    :reason, :sourceSyncedAt, :now,
				    :unclassified, :unmatched, :publicId)
				""")
				.param("twinId", v.financialTwinId())
				.param("versionNo", v.versionNo())
				.param("asOf", v.asOf().atOffset(ZoneOffset.UTC))
				.param("dataStart", v.dataStart() == null ? null : v.dataStart().atOffset(ZoneOffset.UTC))
				.param("dataEnd", v.dataEnd() == null ? null : v.dataEnd().atOffset(ZoneOffset.UTC))
				.param("cash", v.currentCashBalance())
				// 부채는 NULL 이다. loan_account 에 적재하는 코드가 없어 근거가 없다 (BE-006 미착수).
				// 0 으로 채우면 "부채가 없다" 로 읽히고 BR-031 의 취지와 반대로 작동한다.
				.param("debt", v.debtBalance())
				.param("confidence", v.confidenceLevel())
				.param("coverageDays", v.dataCoverageDays())
				.param("reason", v.generationReason())
				.param("sourceSyncedAt", v.sourceSyncedAt() == null ? null : v.sourceSyncedAt().atOffset(ZoneOffset.UTC))
				.param("now", v.asOf().atOffset(ZoneOffset.UTC))
				.param("unclassified", v.unclassifiedTransactionCount())
				.param("unmatched", v.unmatchedSettlementCount())
				.param("publicId", v.publicId())
				.update();
		return jdbcClient.sql("""
				SELECT twin_version_id FROM financial.financial_twin_version
				 WHERE public_id = :publicId
				""").param("publicId", v.publicId()).query(Long.class).single();
	}

	/**
	 * 버전에 포함된 현금흐름을 스냅샷으로 복사한다 (FR-TWIN-003 · BR-020).
	 *
	 * <p>{@code cash_flow_event} 를 그대로 참조만 하면 나중에 그 행이 바뀌었을 때 과거
	 * Simulation 입력이 달라진다. 계산에 쓰는 값을 버전 안에 복사해 고정한다 —
	 * "과거 Simulation 입력이 보존된다" 가 FR-TWIN-004 의 인수조건이다.
	 *
	 * <p>{@code is_excluded} 는 제외한다. 사용자가 분석에서 뺀 거래를 Twin 에 넣으면
	 * 그 판단이 무시된다 (FR-DATA-013).
	 *
	 * @return 복사한 행 수
	 */
	public int copyCashFlows(long twinVersionId, TwinScope scope, Instant asOf) {
		return jdbcClient.sql("""
				INSERT INTO financial.financial_twin_cash_flow (
				    twin_version_id, source_cash_flow_event_id, event_type, direction, amount,
				    flow_status, category, occurred_at, expected_at, affects_cash_balance, created_at)
				SELECT :twinVersionId, e.cash_flow_event_id, e.event_type, e.direction, e.amount,
				       e.flow_status, e.category, e.occurred_at, e.expected_at,
				       e.affects_cash_balance, :now
				  FROM financial.cash_flow_event e
				 WHERE e.business_id = :businessId
				   AND (CAST(:storeId AS BIGINT) IS NULL OR e.store_id = :storeId OR e.store_id IS NULL)
				   AND e.is_excluded = FALSE
				""")
				.param("twinVersionId", twinVersionId)
				.param("businessId", scope.businessId())
				.param("storeId", scope.storeId())
				.param("now", asOf.atOffset(ZoneOffset.UTC))
				.update();
	}

	/** 확정 반복비의 계산값을 버전 안에 복사한다. 이후 원본을 다시 읽지 않는다. */
	public int copyRecurringPatterns(long twinVersionId, TwinScope scope, Instant asOf) {
		return jdbcClient.sql("""
				INSERT INTO financial.financial_twin_pattern (
				    twin_version_id, source_recurring_pattern_id, category, direction,
				    frequency, interval_value, average_amount, expected_day,
				    merchant_name_normalized, pattern_status, created_at,
				    source_pattern_public_id, effective_from, effective_to)
				SELECT :twinVersionId, p.recurring_pattern_id,
				       COALESCE(p.confirmed_category, p.suggested_category), p.direction,
				       p.frequency, p.interval_value, COALESCE(p.confirmed_amount, p.average_amount),
				       p.expected_day, p.merchant_name_normalized, p.pattern_status, :now,
				       p.public_id, (p.created_at AT TIME ZONE 'Asia/Seoul')::date, p.ends_at
				  FROM financial.recurring_pattern p
				 WHERE p.business_id = :businessId
				   AND (CAST(:storeId AS BIGINT) IS NULL OR p.store_id = :storeId OR p.store_id IS NULL)
				   AND p.pattern_status IN ('CONFIRMED', 'MODIFIED')
				""")
				.param("twinVersionId", twinVersionId)
				.param("businessId", scope.businessId())
				.param("storeId", scope.storeId())
				.param("now", asOf.atOffset(ZoneOffset.UTC))
				.update();
	}

	/** 빈 목록도 복사가 끝났음을 표시한다. 호출자는 버전 생성 트랜잭션 안에서만 사용한다. */
	public void markRecurringSnapshotComplete(long twinVersionId) {
		jdbcClient.sql("""
				UPDATE financial.financial_twin_version
				   SET recurring_snapshot_complete = TRUE WHERE twin_version_id = :twinVersionId
				""").param("twinVersionId", twinVersionId).update();
	}

	/** 버전 1행이 될 값. 시계와 {@code public_id} 는 부르는 쪽이 정한다. */
	public record NewTwinVersion(
			long financialTwinId,
			long versionNo,
			Instant asOf,
			Instant dataStart,
			Instant dataEnd,
			long currentCashBalance,
			Long debtBalance,
			String confidenceLevel,
			Integer dataCoverageDays,
			String generationReason,
			Instant sourceSyncedAt,
			int unclassifiedTransactionCount,
			int unmatchedSettlementCount,
			String publicId) {}
}
