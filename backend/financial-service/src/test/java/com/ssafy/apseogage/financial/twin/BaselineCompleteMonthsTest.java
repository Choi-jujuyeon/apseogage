package com.ssafy.apseogage.financial.twin;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.financial.PostgresTestSupport;
import com.ssafy.apseogage.financial.RedisTestSupport;
import com.ssafy.apseogage.financial.common.api.PublicId;
import com.ssafy.apseogage.financial.twin.domain.TwinScope;
import com.ssafy.apseogage.financial.twin.infrastructure.BaselineInputReader;
import java.time.Instant;
import java.time.YearMonth;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 월평균에 쓸 달을 <b>수집 구간</b>으로 판정한다 — 거래 존재 여부로 판정하지 않는다.
 *
 * <p>고치기 전에는 {@code BaselineInputReader} 가 {@code completeCashMonths} 자리에
 * {@code List.of()} 를 넘겨, 어떤 자료를 넣어도 계산 가능 개월이 0 이었다.
 * 그래서 화면 월평균이 항상 "자료 부족" 이었다 (2026-09-21 운영 실측).
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestSupport.class, RedisTestSupport.class})
class BaselineCompleteMonthsTest {

	@Autowired BaselineInputReader reader;
	@Autowired JdbcTemplate jdbc;

	static final long BUSINESS = 259040;
	static final long STORE = 259041;

	/** 2026-09-15. 이번 달(2026-09)은 아직 끝나지 않았다. */
	static final Instant AS_OF = Instant.parse("2026-09-15T03:00:00Z");

	@BeforeEach @AfterEach void clean() {
		jdbc.update("DELETE FROM financial.data_source WHERE business_id=?", BUSINESS);
	}

	@Test void countsOnlyMonthsFullyInsideTheCollectionWindow() {
		// 2025-09-09 부터 수집 — 2025-09 는 앞 8일이 빠져 반쪽이다.
		bankSource("2025-09-09T00:00:00+09:00", "2026-09-30T00:00:00+09:00");

		var months = read().completeCashMonths();

		assertThat(months).doesNotContain(YearMonth.of(2025, 9));
		assertThat(months).contains(YearMonth.of(2025, 10), YearMonth.of(2026, 8));
	}

	@Test void excludesTheUnfinishedCurrentMonth() {
		bankSource("2020-01-01T00:00:00+09:00", "2030-01-01T00:00:00+09:00");

		assertThat(read().completeCashMonths()).doesNotContain(YearMonth.of(2026, 9));
	}

	@Test void takesTwelveFinishedMonthsWhenCollectionCoversThem() {
		bankSource("2020-01-01T00:00:00+09:00", "2030-01-01T00:00:00+09:00");

		// 평균 창은 base-12 .. base-1 이다. base(2026-09)는 아직 끝나지 않아 빠진다.
		assertThat(read().completeCashMonths()).hasSize(12)
				.startsWith(YearMonth.of(2025, 9)).endsWith(YearMonth.of(2026, 8));
	}

	@Test void ignoresDisconnectedSources() {
		bankSource("2020-01-01T00:00:00+09:00", "2030-01-01T00:00:00+09:00", "DISCONNECTED");

		assertThat(read().completeCashMonths()).isEmpty();
	}

	@Test void ignoresSourcesWithoutADeclaredWindow() {
		bankSource(null, null);

		assertThat(read().completeCashMonths()).isEmpty();
	}

	/**
	 * 반쪽씩 가진 두 소스를 합쳐서 인정하지 않는다.
	 *
	 * <p>보수적으로 빼는 쪽을 고른다. 덜 세는 것은 남은 달의 평균을 왜곡하지 않지만,
	 * 잘못 인정한 달은 그 달의 누락분만큼 평균을 끌어내린다.
	 */
	@Test void doesNotMergeTwoPartialWindowsIntoOneCompleteMonth() {
		bankSource("2026-08-01T00:00:00+09:00", "2026-08-15T00:00:00+09:00");
		bankSource("2026-08-15T00:00:00+09:00", "2026-09-01T00:00:00+09:00");

		assertThat(read().completeCashMonths()).doesNotContain(YearMonth.of(2026, 8));
	}

	@Test void returnsNothingWhenNoAccountIsConnected() {
		assertThat(read().completeCashMonths()).isEmpty();
	}

	/**
	 * 사업자 공용 범위({@code storeId == null})에서도 조회가 성립해야 한다.
	 *
	 * <p>{@code (:storeId IS NULL OR store_id = :storeId)} 로 쓰면 null 을 넘길 때
	 * 드라이버가 타입 없는 null 을 보내 Postgres 가 파라미터 타입을 추론하지 못하고
	 * {@code BadSqlGrammarException} 이 난다. 매장이 있는 케이스만 테스트하면 놓친다.
	 */
	@Test void worksForBusinessWideScopeWhereStoreIsNull() {
		jdbc.update("""
				INSERT INTO financial.data_source(business_id,store_id,source_type,connection_status,is_mock,
					public_id,provides_item_level_sales,provider,collection_start_at,collection_end_at,created_at,updated_at)
				VALUES (?,NULL,'BANK_ACCOUNT','CONNECTED',false,?,false,'MOCK',
					'2020-01-01T00:00:00+09:00'::timestamptz,'2030-01-01T00:00:00+09:00'::timestamptz,now(),now())
				""", BUSINESS, PublicId.generate(PublicId.Prefix.DATA_SOURCE).value());

		var months = reader.read(-1L, new TwinScope(BUSINESS, null), AS_OF, 0L, false).completeCashMonths();

		assertThat(months).hasSize(12).endsWith(YearMonth.of(2026, 8));
	}

	/** 매장 범위 조회가 다른 매장의 수집 구간을 끌어오지 않는다. */
	@Test void doesNotBorrowAnotherStoresWindow() {
		jdbc.update("""
				INSERT INTO financial.data_source(business_id,store_id,source_type,connection_status,is_mock,
					public_id,provides_item_level_sales,provider,collection_start_at,collection_end_at,created_at,updated_at)
				VALUES (?,?,'BANK_ACCOUNT','CONNECTED',false,?,false,'MOCK',
					'2020-01-01T00:00:00+09:00'::timestamptz,'2030-01-01T00:00:00+09:00'::timestamptz,now(),now())
				""", BUSINESS, STORE + 1, PublicId.generate(PublicId.Prefix.DATA_SOURCE).value());

		assertThat(read().completeCashMonths()).isEmpty();
	}

	private com.ssafy.apseogage.financial.twin.domain.BaselineInput read() {
		return reader.read(-1L, new TwinScope(BUSINESS, STORE), AS_OF, 0L, false);
	}

	private void bankSource(String from, String to) {
		bankSource(from, to, "CONNECTED");
	}

	private void bankSource(String from, String to, String status) {
		jdbc.update("""
				INSERT INTO financial.data_source(business_id,store_id,source_type,connection_status,is_mock,
					public_id,provides_item_level_sales,provider,collection_start_at,collection_end_at,created_at,updated_at)
				VALUES (?,?,'BANK_ACCOUNT',?,false,?,false,'MOCK',?::timestamptz,?::timestamptz,now(),now())
				""", BUSINESS, STORE, status,
				PublicId.generate(PublicId.Prefix.DATA_SOURCE).value(), from, to);
	}
}
