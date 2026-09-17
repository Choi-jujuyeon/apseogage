package com.ssafy.apseogage.financial.twin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.apseogage.financial.PostgresTestSupport;
import com.ssafy.apseogage.financial.RedisTestSupport;
import com.ssafy.apseogage.financial.common.api.PublicId;
import com.ssafy.apseogage.financial.datasource.domain.ConfidenceLevel;
import com.ssafy.apseogage.financial.twin.application.TwinVersionWriter;
import com.ssafy.apseogage.financial.twin.domain.TwinScope;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Twin 버전을 만드는 경로 (BE-018 · FR-TWIN-001·002·003 · FR-DATA-019·020).
 *
 * <p>이 서비스에서 Twin 을 만드는 코드가 처음 생긴 것이라 실제 DB 로 확인한다.
 * 특히 V12 의 부분 유니크 둘은 SQL 로만 검증할 수 있다 — 매장 Twin 과 공용 Twin 이
 * 서로 다른 인덱스에 걸리는지는 단위 테스트로 볼 수 없다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestSupport.class, RedisTestSupport.class})
class TwinVersionWriterTest {

	private static final long BUSINESS = 9900L;
	private static final long OTHER_BUSINESS = 9901L;
	private static final long STORE = 9902L;

	@Autowired
	private TwinVersionWriter writer;

	@Autowired
	private JdbcTemplate jdbc;

	private long dataSourceId;

	@BeforeEach
	void setUp() {
		for (long business : new long[] {BUSINESS, OTHER_BUSINESS}) {
			for (String table : new String[] {"diagnostic_snapshot", "financial_twin_baseline"}) {
				jdbc.update("DELETE FROM financial." + table + " WHERE twin_version_id IN"
						+ " (SELECT v.twin_version_id FROM financial.financial_twin_version v"
						+ " JOIN financial.financial_twin t USING(financial_twin_id) WHERE t.business_id=?)", business);
			}
			jdbc.update("DELETE FROM financial.financial_twin_cash_flow WHERE twin_version_id IN"
					+ " (SELECT v.twin_version_id FROM financial.financial_twin_version v"
					+ "  JOIN financial.financial_twin t ON t.financial_twin_id = v.financial_twin_id"
					+ "  WHERE t.business_id = ?)", business);
			jdbc.update("DELETE FROM financial.financial_twin_version WHERE financial_twin_id IN"
					+ " (SELECT financial_twin_id FROM financial.financial_twin WHERE business_id = ?)", business);
			jdbc.update("DELETE FROM financial.financial_twin WHERE business_id = ?", business);
			jdbc.update("DELETE FROM financial.cash_flow_event WHERE business_id = ?", business);
			jdbc.update("DELETE FROM financial.financial_account WHERE business_id = ?", business);
			jdbc.update("DELETE FROM financial.data_source WHERE business_id = ?", business);
		}
		dataSourceId = insertDataSource(BUSINESS);
	}

	@Test
	@DisplayName("현금성 계좌 잔액을 합산해 버전에 남긴다 (FR-DATA-019)")
	void sumsVerifiedAccountBalances() {
		insertAccount(BUSINESS, null, 3_000_000L, "VERIFIED");
		insertAccount(BUSINESS, null, 1_500_000L, "VERIFIED");

		var created = writer.create(TwinScope.shared(BUSINESS), "INITIAL_SYNC");

		assertThat(created.currentCashBalance()).isEqualTo(4_500_000L);
		assertThat(jdbc.queryForObject("SELECT current_cash_balance FROM financial.financial_twin_version"
				+ " WHERE twin_version_id = ?", Long.class, created.twinVersionId()))
				.as("합계가 계좌별 원본의 합과 원 단위까지 일치한다").isEqualTo(4_500_000L);
	}

	@Test
	@DisplayName("소유 확인되지 않은 계좌는 현금에 넣지 않는다 (FR-DATA-024)")
	void unverifiedAccountsAreNotCounted() {
		insertAccount(BUSINESS, null, 3_000_000L, "VERIFIED");
		insertAccount(BUSINESS, null, 9_000_000L, "PENDING");
		insertAccount(BUSINESS, null, 7_000_000L, "FAILED");

		assertThat(writer.create(TwinScope.shared(BUSINESS), "INITIAL_SYNC").currentCashBalance())
				.as("쓸 수 없는 돈을 현금으로 세면 안 된다").isEqualTo(3_000_000L);
	}

	@Test
	@DisplayName("부채는 NULL 이다 — 0 으로 채우면 부채가 없다고 읽힌다 (BR-031)")
	void debtBalanceStaysNull() {
		insertAccount(BUSINESS, null, 1_000_000L, "VERIFIED");

		var created = writer.create(TwinScope.shared(BUSINESS), "INITIAL_SYNC");

		assertThat(jdbc.queryForObject("SELECT debt_balance FROM financial.financial_twin_version"
				+ " WHERE twin_version_id = ?", Long.class, created.twinVersionId()))
				.as("loan_account 에 적재하는 코드가 없어 근거가 없다").isNull();
	}

	@Test
	@DisplayName("매장 없는 사업장도 Twin 을 갖는다 (OI-040)")
	void sharedTwinIsCreatedWithoutStore() {
		insertAccount(BUSINESS, null, 500_000L, "VERIFIED");

		var created = writer.create(TwinScope.shared(BUSINESS), "INITIAL_SYNC");

		assertThat(created.versionNo()).isEqualTo(1L);
		assertThat(jdbc.queryForObject("SELECT store_id FROM financial.financial_twin"
				+ " WHERE business_id = ?", Long.class, BUSINESS)).isNull();
	}

	@Test
	@DisplayName("같은 범위로 두 번 불러도 Twin 은 하나이고 버전만 는다")
	void secondCallAddsVersionNotTwin() {
		insertAccount(BUSINESS, null, 500_000L, "VERIFIED");

		long first = writer.create(TwinScope.shared(BUSINESS), "INITIAL_SYNC").versionNo();
		long second = writer.create(TwinScope.shared(BUSINESS), "INCREMENTAL_SYNC").versionNo();

		assertThat(first).isEqualTo(1L);
		assertThat(second).as("FR-TWIN-004 새 데이터는 새 버전이다").isEqualTo(2L);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM financial.financial_twin"
				+ " WHERE business_id = ?", Integer.class, BUSINESS))
				.as("Twin 행은 하나다 — 부분 유니크가 막는다").isEqualTo(1);
	}

	@Test
	@DisplayName("매장 Twin 과 공용 Twin 은 서로 다른 행이다")
	void storeTwinAndSharedTwinCoexist() {
		insertAccount(BUSINESS, null, 500_000L, "VERIFIED");

		writer.create(TwinScope.shared(BUSINESS), "INITIAL_SYNC");
		writer.create(new TwinScope(BUSINESS, STORE), "INITIAL_SYNC");

		assertThat(jdbc.queryForObject("SELECT count(*) FROM financial.financial_twin"
				+ " WHERE business_id = ?", Integer.class, BUSINESS))
				.as("기획서 §77 은 매장당 하나이고, 공용은 그와 별개다").isEqualTo(2);
	}

	@Test
	@DisplayName("확정 현금흐름을 버전 안에 복사해 고정한다 (FR-TWIN-004)")
	void copiesCashFlowsIntoVersion() {
		insertAccount(BUSINESS, null, 500_000L, "VERIFIED");
		insertEvent(BUSINESS, 120_000L, "OBSERVED", false);
		insertEvent(BUSINESS, 80_000L, "OBSERVED", false);

		var created = writer.create(TwinScope.shared(BUSINESS), "INITIAL_SYNC");

		assertThat(created.cashFlowCount()).isEqualTo(2);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM financial.financial_twin_cash_flow"
				+ " WHERE twin_version_id = ?", Integer.class, created.twinVersionId())).isEqualTo(2);
	}

	@Test
	@DisplayName("사용자가 분석에서 제외한 거래는 Twin 에 넣지 않는다 (FR-DATA-013)")
	void excludedEventsAreSkipped() {
		insertAccount(BUSINESS, null, 500_000L, "VERIFIED");
		insertEvent(BUSINESS, 120_000L, "OBSERVED", false);
		insertEvent(BUSINESS, 999_000L, "OBSERVED", true);

		assertThat(writer.create(TwinScope.shared(BUSINESS), "INITIAL_SYNC").cashFlowCount())
				.isEqualTo(1);
	}

	@Test
	@DisplayName("자료가 3개월 미만이면 LOW 다 — 확정 표현을 쓸 수 없다 (FR-TWIN-008)")
	void shortHistoryIsLowConfidence() {
		insertAccount(BUSINESS, null, 500_000L, "VERIFIED");
		insertEvent(BUSINESS, 10_000L, "OBSERVED", false);

		assertThat(writer.create(TwinScope.shared(BUSINESS), "INITIAL_SYNC").confidenceLevel())
				.isEqualTo(ConfidenceLevel.LOW);
	}

	@Test
	@DisplayName("타 사업장의 계좌와 거래를 세지 않는다 (NFR-007)")
	void otherBusinessIsNotCounted() {
		insertAccount(BUSINESS, null, 500_000L, "VERIFIED");
		long theirSource = insertDataSource(OTHER_BUSINESS);
		insertAccount(OTHER_BUSINESS, null, 9_000_000L, "VERIFIED");
		insertEvent(OTHER_BUSINESS, theirSource, 777_000L, "OBSERVED", false);

		var created = writer.create(TwinScope.shared(BUSINESS), "INITIAL_SYNC");

		assertThat(created.currentCashBalance()).isEqualTo(500_000L);
		assertThat(created.cashFlowCount()).isZero();
	}

	@Test
	@DisplayName("사업장 식별자가 없으면 범위를 만들 수 없다")
	void rejectsMissingBusiness() {
		assertThatThrownBy(() -> TwinScope.shared(0L))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("businessId");
	}

	// ── fixtures ────────────────────────────────────────────────

	private long insertDataSource(long businessId) {
		String publicId = PublicId.generate(PublicId.Prefix.DATA_SOURCE).value();
		jdbc.update("INSERT INTO financial.data_source"
				+ " (business_id, source_type, connection_status, is_mock, public_id,"
				+ "  provides_item_level_sales, provider, store_id, created_at, updated_at)"
				+ " VALUES (?, 'BANK_ACCOUNT', 'DISCONNECTED', true, ?, false, 'SSAFY_FINANCE', NULL, now(), now())",
				businessId, publicId);
		return jdbc.queryForObject("SELECT data_source_id FROM financial.data_source WHERE public_id = ?",
				Long.class, publicId);
	}

	private void insertAccount(long businessId, Long storeId, long balance, String verification) {
		long source = businessId == BUSINESS ? dataSourceId : insertDataSource(businessId);
		jdbc.update("INSERT INTO financial.financial_account"
				+ " (business_id, data_source_id, external_account_id, current_balance, is_primary,"
				+ "  created_at, updated_at, store_id, verification_status)"
				+ " VALUES (?, ?, ?, ?, false, now(), now(), ?, ?)",
				businessId, source, "acct-" + UUID.randomUUID(), balance, storeId, verification);
	}

	private void insertEvent(long businessId, long amount, String flowStatus, boolean excluded) {
		insertEvent(businessId, dataSourceId, amount, flowStatus, excluded);
	}

	private void insertEvent(long businessId, long sourceId, long amount, String flowStatus, boolean excluded) {
		jdbc.update("INSERT INTO financial.cash_flow_event"
				+ " (business_id, event_type, direction, amount, flow_status, occurred_at,"
				+ "  source_type, affects_cash_balance, is_excluded, is_one_time, created_at, updated_at,"
				+ "  classification_source, user_confirmed, review_status, store_id, public_id)"
				+ " VALUES (?, 'BANK_TRANSACTION', 'IN', ?, ?, ?, 'BANK', true, ?, false, now(), now(),"
				+ "         'UNCLASSIFIED', false, 'NEEDS_REVIEW', NULL, ?)",
				businessId, amount, flowStatus,
				LocalDate.of(2026, 9, 1).atStartOfDay(java.time.ZoneId.of("Asia/Seoul")).toOffsetDateTime(),
				excluded, PublicId.generate(PublicId.Prefix.CASH_FLOW_EVENT).value());
	}
}
