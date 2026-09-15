package com.ssafy.apseogage.financial.settlement.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.financial.PostgresTestSupport;
import com.ssafy.apseogage.financial.RedisTestSupport;
import com.ssafy.apseogage.financial.common.api.PublicId;
import com.ssafy.apseogage.financial.settlement.infrastructure.PendingSettlementExpectationReader;
import com.ssafy.apseogage.financial.transaction.application.CashFlowEventWriter;
import com.ssafy.apseogage.financial.transaction.domain.PosSaleNormalizer;
import com.ssafy.apseogage.financial.transaction.domain.SourceRecordRef;
import com.ssafy.apseogage.financial.transaction.domain.SourceRecordType;
import com.ssafy.apseogage.financial.transaction.infrastructure.PendingPosNormalizationReader;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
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
 * POS 매출에서 정산 예정을 만드는 경로 (BE-015 · FR-REC-001·002·006).
 *
 * <p>같은 POS 원본이 이벤트 둘을 갖는 것이 이 작업의 핵심이라 실제 DB 로 확인한다 —
 * V11 유니크가 제 축으로 서 있지 않으면 두 번째 INSERT 가 {@code ON CONFLICT DO NOTHING}
 * 에 조용히 먹힌다. 단위 테스트로는 그 침묵을 볼 수 없다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestSupport.class, RedisTestSupport.class})
class SettlementExpectationSweepTest {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");
	private static final long BUSINESS = 9800L;
	private static final long OTHER_BUSINESS = 9801L;
	private static final long STORE = 9802L;

	private SettlementExpectationSweep sweep;

	@Autowired
	private PendingSettlementExpectationReader pending;

	@Autowired
	private SettlementExpectationWriter writer;

	@Autowired
	private CashFlowEventWriter events;

	@Autowired
	private PosSaleNormalizer posNormalizer;

	@Autowired
	private PendingPosNormalizationReader pendingPos;

	@Autowired
	private Clock clock;

	@Autowired
	private JdbcTemplate jdbc;

	private long posSourceId;
	private long bankSourceId;
	private LocalDate future;

	@BeforeEach
	void setUp() {
		sweep = new SettlementExpectationSweep(pending, writer, clock);
		for (long business : new long[] {BUSINESS, OTHER_BUSINESS}) {
			jdbc.update("DELETE FROM financial.settlement_expectation WHERE business_id = ?", business);
			jdbc.update("DELETE FROM financial.cash_flow_event WHERE business_id = ?", business);
			jdbc.update("DELETE FROM financial.pos_daily_sales WHERE business_id = ?", business);
			jdbc.update("DELETE FROM financial.source_record WHERE business_id = ?", business);
			jdbc.update("DELETE FROM financial.settlement_assumption_revision WHERE business_id = ?", business);
			jdbc.update("DELETE FROM financial.settlement_assumption WHERE business_id = ?", business);
			jdbc.update("DELETE FROM financial.data_source WHERE business_id = ?", business);
		}
		posSourceId = insertDataSource(BUSINESS, "POS", "POS_STANDARD_FILE");
		bankSourceId = insertDataSource(BUSINESS, "BANK_ACCOUNT", "SSAFY_FINANCE");
		future = LocalDate.now(clock.withZone(KST)).plusDays(3);
	}

	@Test
	@DisplayName("승인된 가정으로 공제 후 정산 예정을 만든다 (FR-REC-002)")
	void createsExpectationFromApprovedAssumption() {
		long recordId = posSaleWithEvent(BUSINESS, posSourceId, future, "CARD", 100_000L);
		approveAssumption(BUSINESS, posSourceId, bankSourceId, "0.025000", 2);

		assertThat(sweep.sweep(10)).isEqualTo(1);

		assertThat(jdbc.queryForObject("SELECT expected_net_amount FROM financial.settlement_expectation"
				+ " WHERE source_record_id = ?", Long.class, recordId))
				.as("100,000 - HALF_UP(100,000 x 0.025) = 97,500").isEqualTo(97_500L);
		assertThat(jdbc.queryForObject("SELECT deduction_amount FROM financial.settlement_expectation"
				+ " WHERE source_record_id = ?", Long.class, recordId)).isEqualTo(2_500L);
		assertThat(jdbc.queryForObject("SELECT expected_settlement_at::date FROM"
				+ " financial.settlement_expectation WHERE source_record_id = ?", LocalDate.class, recordId))
				.as("매출일 + 달력일 지연").isEqualTo(future.plusDays(2));
		assertThat(jdbc.queryForObject("SELECT settlement_status FROM financial.settlement_expectation"
				+ " WHERE source_record_id = ?", String.class, recordId)).isEqualTo("PENDING");
	}

	@Test
	@DisplayName("한 POS 원본이 매출과 정산 예정 두 이벤트를 갖는다 (FR-REC-001 · OI-054)")
	void oneSourceRecordCarriesBothEvents() {
		long recordId = posSaleWithEvent(BUSINESS, posSourceId, future, "CARD", 100_000L);
		approveAssumption(BUSINESS, posSourceId, bankSourceId, "0.025000", 2);

		sweep.sweep(10);

		assertThat(jdbc.queryForList("SELECT event_type FROM financial.cash_flow_event"
				+ " WHERE source_record_id = ? ORDER BY event_type", String.class, recordId))
				.containsExactly("POS_SALE", "SETTLEMENT");
	}

	@Test
	@DisplayName("매출은 현금이 아니고 정산 예정만 현금이다 — 같은 돈을 두 번 세지 않는다 (BR-001 · FR-REC-006)")
	void onlyTheSettlementCountsTowardCash() {
		posSaleWithEvent(BUSINESS, posSourceId, future, "CARD", 100_000L);
		approveAssumption(BUSINESS, posSourceId, bankSourceId, "0.025000", 2);

		sweep.sweep(10);

		assertThat(jdbc.queryForObject("SELECT coalesce(sum(amount), 0) FROM financial.cash_flow_event"
				+ " WHERE business_id = ? AND affects_cash_balance = true", Long.class, BUSINESS))
				.as("잔액에 드는 것은 정산 예정 하나뿐이다").isEqualTo(97_500L);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM financial.cash_flow_event"
				+ " WHERE business_id = ? AND event_type = 'POS_SALE' AND affects_cash_balance = true",
				Integer.class, BUSINESS))
				.as("POS 매출이 현금으로 세어지면 중복 계상이다 (FR-DATA-019)").isZero();
	}

	@Test
	@DisplayName("두 번 돌려도 예정과 이벤트가 늘지 않는다")
	void secondSweepIsIdempotent() {
		long recordId = posSaleWithEvent(BUSINESS, posSourceId, future, "CARD", 100_000L);
		approveAssumption(BUSINESS, posSourceId, bankSourceId, "0.025000", 2);

		assertThat(sweep.sweep(10)).isEqualTo(1);
		assertThat(sweep.sweep(10)).isZero();

		assertThat(jdbc.queryForObject("SELECT count(*) FROM financial.settlement_expectation"
				+ " WHERE source_record_id = ?", Integer.class, recordId)).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM financial.cash_flow_event"
				+ " WHERE source_record_id = ? AND event_type = 'SETTLEMENT'", Integer.class, recordId))
				.isEqualTo(1);
	}

	@Test
	@DisplayName("승인된 가정이 없으면 만들지 않는다 — 근거 없는 값을 지어내지 않는다")
	void withoutApprovedAssumptionNothingIsCreated() {
		posSaleWithEvent(BUSINESS, posSourceId, future, "CARD", 100_000L);

		assertThat(sweep.sweep(10)).isZero();

		assertThat(expectations(BUSINESS)).isZero();
	}

	@Test
	@DisplayName("DEFERRED 가정은 쓰지 않는다 — 승인 전과 같다")
	void deferredAssumptionIsNotUsed() {
		posSaleWithEvent(BUSINESS, posSourceId, future, "CARD", 100_000L);
		jdbc.update("INSERT INTO financial.settlement_assumption"
				+ " (business_id, store_id, pos_source_id, bank_source_id, version, status,"
				+ "  evidence_hash, request_hash, decided_by, decided_at)"
				+ " VALUES (?, ?, ?, ?, 1, 'DEFERRED', repeat('a', 64), repeat('b', 64), 1, now())",
				BUSINESS, STORE, posSourceId, bankSourceId);

		assertThat(sweep.sweep(10)).isZero();
		assertThat(expectations(BUSINESS)).isZero();
	}

	@Test
	@DisplayName("승인된 가정이 둘이면 고르지 않고 건너뛴다")
	void ambiguousAssumptionIsSkipped() {
		posSaleWithEvent(BUSINESS, posSourceId, future, "CARD", 100_000L);
		long otherBank = insertDataSource(BUSINESS, "BANK_ACCOUNT", "SSAFY_FINANCE");
		approveAssumption(BUSINESS, posSourceId, bankSourceId, "0.025000", 2);
		approveAssumption(BUSINESS, posSourceId, otherBank, "0.040000", 5);

		assertThat(sweep.sweep(10)).isZero();
		assertThat(expectations(BUSINESS)).as("어느 공제율을 쓸지 정할 근거가 없다").isZero();
	}

	@Test
	@DisplayName("현금 매출에는 정산 예정을 만들지 않는다 — 오지 않을 입금이다")
	void cashSalesGetNoExpectation() {
		posSaleWithEvent(BUSINESS, posSourceId, future, "CASH", 200_000L);
		approveAssumption(BUSINESS, posSourceId, bankSourceId, "0.025000", 2);

		assertThat(sweep.sweep(10)).isZero();
		assertThat(expectations(BUSINESS)).isZero();
	}

	@Test
	@DisplayName("이미 발생한 매출은 만들지 않는다 — BE-008 계약이 과거·당일을 거부한다")
	void pastSalesAreNotProjected() {
		LocalDate past = LocalDate.now(clock.withZone(KST)).minusDays(1);
		posSaleWithEvent(BUSINESS, posSourceId, past, "CARD", 100_000L);
		approveAssumption(BUSINESS, posSourceId, bankSourceId, "0.025000", 2);

		assertThat(sweep.sweep(10)).isZero();
		assertThat(expectations(BUSINESS))
				.as("계약을 바꾸기 전에는 과거 매출의 정산 예정을 만들지 않는다").isZero();
	}

	@Test
	@DisplayName("매출 이벤트가 없는 원본은 건너뛴다 — 정규화가 먼저다")
	void skipsRecordsWithoutSaleEvent() {
		insertPosRecord(BUSINESS, posSourceId, future, "CARD", 100_000L);
		approveAssumption(BUSINESS, posSourceId, bankSourceId, "0.025000", 2);

		assertThat(sweep.sweep(10)).isZero();
		assertThat(expectations(BUSINESS)).isZero();
	}

	@Test
	@DisplayName("타 사업장의 매출을 건드리지 않는다 (NFR-007)")
	void otherBusinessIsUntouched() {
		long theirPos = insertDataSource(OTHER_BUSINESS, "POS", "POS_STANDARD_FILE");
		posSaleWithEvent(OTHER_BUSINESS, theirPos, future, "CARD", 500_000L);
		posSaleWithEvent(BUSINESS, posSourceId, future, "CARD", 100_000L);
		approveAssumption(BUSINESS, posSourceId, bankSourceId, "0.025000", 2);

		sweep.sweep(10);

		assertThat(expectations(BUSINESS)).isEqualTo(1);
		assertThat(expectations(OTHER_BUSINESS)).as("가정을 승인하지 않은 사업장이다").isZero();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM financial.settlement_expectation e"
				+ " JOIN financial.cash_flow_event c ON c.cash_flow_event_id = e.cash_flow_event_id"
				+ " WHERE e.business_id <> c.business_id", Integer.class))
				.as("예정과 이벤트의 사업장이 어긋난 행이 없다").isZero();
	}

	// ── fixtures ────────────────────────────────────────────────

	private int expectations(long businessId) {
		return jdbc.queryForObject("SELECT count(*) FROM financial.settlement_expectation"
				+ " WHERE business_id = ?", Integer.class, businessId);
	}

	/**
	 * POS 원본 + BE-013 이 만들었을 매출 이벤트까지. 이 스윕의 입력 상태다.
	 *
	 * <p>매출 이벤트를 손으로 INSERT 하지 않고 실제 변환기를 태운다 — 두 이벤트가 같은
	 * 유니크 축을 지나는지가 이 테스트의 관심사라 한쪽만 가짜로 넣으면 의미가 없다.
	 */
	private long posSaleWithEvent(long businessId, long sourceId, LocalDate day, String method, long net) {
		long recordId = insertPosRecord(businessId, sourceId, day, method, net);
		var pos = pendingPos.findPending(recordId - 1, recordId, 1).stream()
				.findFirst().orElseThrow();
		events.write(posNormalizer,
				new SourceRecordRef(businessId, STORE, recordId, SourceRecordType.POS_SALE),
				pos.sales());
		return recordId;
	}

	private long insertPosRecord(long businessId, long sourceId, LocalDate day, String method, long net) {
		String fingerprint = "pos-" + UUID.randomUUID();
		jdbc.update("INSERT INTO financial.source_record"
				+ " (data_source_id, business_id, store_id, source_fingerprint, record_type,"
				+ "  received_at, payload_location, payload_hash, record_status, created_at, updated_at)"
				+ " VALUES (?, ?, ?, ?, 'POS_SALE', now(), 's3://bucket/file.csv', 'hash',"
				+ "         'NORMALIZED', now(), now())",
				sourceId, businessId, STORE, fingerprint);
		long recordId = jdbc.queryForObject(
				"SELECT source_record_id FROM financial.source_record WHERE source_fingerprint = ?",
				Long.class, fingerprint);
		jdbc.update("INSERT INTO financial.pos_daily_sales"
				+ " (sales_date, day_of_week, is_business_day, payment_method, gross_sales_amount,"
				+ "  cancel_amount, refund_amount, net_sales_amount, order_count, created_at, updated_at,"
				+ "  business_id, data_source_id, source_record_id, store_id)"
				+ " VALUES (?, ?, true, ?, ?, 0, 0, ?, 10, now(), now(), ?, ?, ?, ?)",
				day, day.getDayOfWeek().name(), method, net, net, businessId, sourceId, recordId, STORE);
		return recordId;
	}

	private long insertDataSource(long businessId, String sourceType, String provider) {
		String publicId = PublicId.generate(PublicId.Prefix.DATA_SOURCE).value();
		jdbc.update("INSERT INTO financial.data_source"
				+ " (business_id, source_type, connection_status, is_mock, public_id,"
				+ "  provides_item_level_sales, provider, store_id, created_at, updated_at)"
				+ " VALUES (?, ?, 'DISCONNECTED', true, ?, false, ?, ?, now(), now())",
				businessId, sourceType, publicId, provider, STORE);
		return jdbc.queryForObject(
				"SELECT data_source_id FROM financial.data_source WHERE public_id = ?",
				Long.class, publicId);
	}

	/** BE-008 이 사용자 승인으로 남겼을 가정. 이 값이 없으면 예정을 만들 근거가 없다. */
	private void approveAssumption(long businessId, long posSource, long bankSource, String rate, int lagDays) {
		jdbc.update("INSERT INTO financial.settlement_assumption"
				+ " (business_id, store_id, pos_source_id, bank_source_id, version, status,"
				+ "  approved_rate, approved_lag_days, evidence_hash, request_hash, decided_by, decided_at)"
				+ " VALUES (?, ?, ?, ?, 1, 'CONFIRMED', ?::numeric, ?, repeat('a', 64), repeat('b', 64), 1, now())",
				businessId, STORE, posSource, bankSource, rate, lagDays);
	}
}
