package com.ssafy.apseogage.financial;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * V1 → V2 업그레이드와 분류 저장 계약 (S15P21A308-237, BE-012).
 *
 * <p>HTTP·엔진 구현 테스트가 아니다. <b>마이그레이션이 실제로 도는지</b>와 저장한 값이
 * 그대로 조회되는지만 본다. 이 검증을 할 수 없다는 이유로 AI-001 MR 에서 마이그레이션을
 * 미뤘고, Docker 를 확보한 뒤 여기서 확인한다.
 *
 * <p>구조는 {@code SimulationStorageMigrationTest}(S15P21A308-224) 를 따랐다.
 */
@Testcontainers
class RecurringPatternStorageMigrationTest {

	@Container
	static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17.11")
			.withDatabaseName("recurring_pattern_migration_test")
			.withInitScript("db/init-test-schema.sql");

	@BeforeEach
	void seedExistingV1() throws Exception {
		// 이 클래스가 자기 컨테이너를 소유한다. 개발자·공용 DataSource 를 지우지 않는다.
		try (var c = connection(); var statement = c.createStatement()) {
			statement.execute("DROP SCHEMA financial CASCADE");
			statement.execute("CREATE SCHEMA financial");
		}
		flyway("1").migrate();
		try (var c = connection()) {
			ScriptUtils.executeSqlScript(c, new ClassPathResource("db/v1-recurring-pattern-fixture.sql"));
		}
	}

	@Test
	@DisplayName("V1 DB 를 업그레이드해도 기존 값과 V1 checksum 이 그대로다")
	void upgradesWithoutRewritingLegacyDataOrV1Checksum() throws Exception {
		String checksum = scalar(
				"SELECT checksum FROM financial.flyway_schema_history_financial WHERE version='1'");

		assertThat(flyway("latest").migrate().migrationsExecuted).isEqualTo(1);

		// category 를 suggested_category 로 옮겼을 뿐 값은 그대로다.
		assertThat(scalar("SELECT suggested_category FROM financial.recurring_pattern WHERE recurring_pattern_id=1"))
				.isEqualTo("RENT");
		assertThat(scalar("SELECT suggested_category FROM financial.recurring_pattern WHERE recurring_pattern_id=2"))
				.isNull();
		assertThat(scalar("SELECT average_amount || ':' || confidence FROM financial.recurring_pattern WHERE recurring_pattern_id=1"))
				.isEqualTo("2500000:0.9400");
		assertThat(scalar("SELECT public_id FROM financial.recurring_pattern WHERE recurring_pattern_id=2"))
				.isEqualTo("rp_legacy_unclassified");

		assertThat(scalar("SELECT checksum FROM financial.flyway_schema_history_financial WHERE version='1'"))
				.as("V1 을 고치면 전 서비스가 기동을 거부한다")
				.isEqualTo(checksum);
		assertThat(flyway("latest").migrate().migrationsExecuted)
				.as("재실행이 안전하다")
				.isZero();
		assertThat(flyway("latest").validateWithResult().validationSuccessful).isTrue();
	}

	@Test
	@DisplayName("빈 DB 에서도 V1·V2 가 순서대로 적용된다")
	void appliesOnEmptyDatabase() throws Exception {
		try (var c = connection(); var statement = c.createStatement()) {
			statement.execute("DROP SCHEMA financial CASCADE");
			statement.execute("CREATE SCHEMA financial");
		}

		assertThat(flyway("latest").migrate().migrationsExecuted).isEqualTo(2);
		assertThat(scalar("SELECT count(*) FROM information_schema.tables"
				+ " WHERE table_schema='financial' AND table_name NOT LIKE 'flyway_schema_history%'"))
				.as("V2 는 컬럼만 더한다. 테이블 수는 그대로다")
				.isEqualTo("28");
		assertThat(scalar("SELECT count(*) FROM information_schema.tables"
				+ " WHERE table_schema IN ('core','simulation','notification')"))
				.as("다른 서비스 스키마를 건드리지 않는다 (CLAUDE.md 6)")
				.isEqualTo("0");
	}

	@Test
	@DisplayName("backfill 이 행마다 다르다 — 미분류를 확정된 것처럼 만들지 않는다")
	void backfillIsPerRowNotBlanket() throws Exception {
		flyway("latest").migrate();

		// 분류된 행: 확인이 필요 없다.
		assertThat(scalar("SELECT needs_review || ':' || coalesce(review_reason,'-')"
				+ " FROM financial.recurring_pattern WHERE recurring_pattern_id=1"))
				.isEqualTo("false:-");

		// 미분류 행: 확인 대상으로 남아야 한다 (FR-NORM-009, FR-NORM-013).
		assertThat(scalar("SELECT needs_review || ':' || review_reason"
				+ " FROM financial.recurring_pattern WHERE recurring_pattern_id=2"))
				.as("일괄 false 로 채우면 이 행이 확인 목록에서 빠진다")
				.isEqualTo("true:UNCLASSIFIED");

		// 미분류여도 출처는 MERCHANT_RULE 이다 — Rule 이 "일치 항목 없음" 을 판정했다.
		assertThat(scalar("SELECT count(*) FROM financial.recurring_pattern WHERE category_source='MERCHANT_RULE'"))
				.isEqualTo("2");
	}

	@Test
	@DisplayName("occurrence_count 는 상수가 아니라 실제 근거 거래 수다")
	void occurrenceCountComesFromEvidenceRows() throws Exception {
		flyway("latest").migrate();

		assertThat(scalar("SELECT occurrence_count FROM financial.recurring_pattern WHERE recurring_pattern_id=1"))
				.as("recurring_pattern_event 2 건")
				.isEqualTo("2");
		assertThat(scalar("SELECT occurrence_count FROM financial.recurring_pattern WHERE recurring_pattern_id=2"))
				.as("근거 거래가 없다")
				.isEqualTo("0");
	}

	@Test
	@DisplayName("새 컬럼에 기본값을 두지 않는다 — 미입력과 0 을 구분한다")
	void newColumnsHaveNoDefaults() throws Exception {
		flyway("latest").migrate();

		assertThat(scalar("SELECT count(*) FROM information_schema.columns"
				+ " WHERE table_schema='financial' AND table_name='recurring_pattern'"
				+ " AND column_name IN ('confirmed_category','category_confidence','category_reason',"
				+ "'review_reason','ends_at') AND column_default IS NOT NULL"))
				.isEqualTo("0");
	}

	@Test
	@DisplayName("저장한 분류 판정이 그대로 조회된다")
	void storedJudgementRoundTrips() throws Exception {
		flyway("latest").migrate();
		try (var c = connection(); var statement = c.createStatement()) {
			statement.executeUpdate("""
					UPDATE financial.recurring_pattern
					SET suggested_category='UTILITY', category_source='MERCHANT_RULE',
					    category_confidence=0.7500, category_reason='상대방·적요에서 ''전력'' 일치',
					    needs_review=true, review_reason='LOW_CONFIDENCE', occurrence_count=4
					WHERE recurring_pattern_id=2
					""");
		}

		assertThat(scalar("SELECT suggested_category || '|' || category_source || '|' || category_confidence"
				+ " || '|' || review_reason || '|' || occurrence_count"
				+ " FROM financial.recurring_pattern WHERE recurring_pattern_id=2"))
				.isEqualTo("UTILITY|MERCHANT_RULE|0.7500|LOW_CONFIDENCE|4");
		assertThat(scalar("SELECT category_reason FROM financial.recurring_pattern WHERE recurring_pattern_id=2"))
				.isEqualTo("상대방·적요에서 '전력' 일치");
	}

	@Test
	@DisplayName("사용자 확정은 추정 출처를 덮지 않는다 (FR-NORM-008, FR-NORM-010)")
	void userConfirmationPreservesTheOriginalEstimate() throws Exception {
		flyway("latest").migrate();
		update("UPDATE financial.recurring_pattern SET confirmed_category=? WHERE recurring_pattern_id=1", "LEASE");

		assertThat(scalar("SELECT suggested_category || '→' || confirmed_category || ' by ' || category_source"
				+ " FROM financial.recurring_pattern WHERE recurring_pattern_id=1"))
				.as("Rule 은 임대료라 했는데 사용자가 리스로 고쳤다 — 그 이력이 남는다")
				.isEqualTo("RENT→LEASE by MERCHANT_RULE");
	}

	@ParameterizedTest
	@ValueSource(strings = {"USER_INPUT", "AI", "merchant_rule", ""})
	@DisplayName("category_source 는 추정 출처만 받는다 — 사용자 확정은 confirmed_category 다")
	void rejectsUnknownCategorySource(String source) {
		flyway("latest").migrate();
		assertCheckViolation(
				"UPDATE financial.recurring_pattern SET category_source=? WHERE recurring_pattern_id=1", source);
	}

	@ParameterizedTest
	@ValueSource(strings = {"NONE", "low_confidence", "MIXED", ""})
	@DisplayName("review_reason 은 정의된 네 값만 받는다")
	void rejectsUnknownReviewReason(String reason) {
		flyway("latest").migrate();
		assertCheckViolation(
				"UPDATE financial.recurring_pattern SET review_reason=? WHERE recurring_pattern_id=2", reason);
	}

	@ParameterizedTest
	@ValueSource(strings = {"LOW_CONFIDENCE", "PAYEE_COUNT_UNCERTAIN", "UNCLASSIFIED", "MIXED_AMOUNTS"})
	@DisplayName("도메인의 ReviewReason 네 값을 모두 받는다")
	void acceptsEveryDomainReviewReason(String reason) throws Exception {
		flyway("latest").migrate();
		update("UPDATE financial.recurring_pattern SET review_reason=? WHERE recurring_pattern_id=2", reason);

		assertThat(scalar("SELECT review_reason FROM financial.recurring_pattern WHERE recurring_pattern_id=2"))
				.isEqualTo(reason);
	}

	@Test
	@DisplayName("needs_review 와 review_reason 은 한쪽만 있을 수 없다")
	void reviewFlagAndReasonMustAgree() {
		flyway("latest").migrate();

		// 확인이 필요한데 사유가 없다.
		assertCheckViolation(
				"UPDATE financial.recurring_pattern SET review_reason=? WHERE recurring_pattern_id=2", null);
		// 확인이 필요 없는데 사유가 있다.
		assertCheckViolation(
				"UPDATE financial.recurring_pattern SET review_reason=? WHERE recurring_pattern_id=1",
				"LOW_CONFIDENCE");
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = {"0.0000", "0.6000", "1.0000"})
	@DisplayName("분류 신뢰도는 0~1 이며 미판정은 NULL 이다")
	void acceptsConfidenceRange(String confidence) throws Exception {
		flyway("latest").migrate();
		update("UPDATE financial.recurring_pattern SET category_confidence=?::numeric WHERE recurring_pattern_id=1",
				confidence);

		assertThat(scalar("SELECT category_confidence FROM financial.recurring_pattern WHERE recurring_pattern_id=1"))
				.isEqualTo(confidence);
	}

	@ParameterizedTest
	@ValueSource(strings = {"-0.0001", "1.0001"})
	@DisplayName("0~1 을 벗어난 분류 신뢰도는 거부한다")
	void rejectsConfidenceOutOfRange(String confidence) {
		flyway("latest").migrate();
		assertCheckViolation(
				"UPDATE financial.recurring_pattern SET category_confidence=?::numeric WHERE recurring_pattern_id=1",
				confidence);
	}

	@Test
	@DisplayName("category_reason 은 500 자까지다 — 초과는 자르지 않고 거부한다")
	void categoryReasonIsBoundedAtFiveHundred() throws Exception {
		flyway("latest").migrate();
		update("UPDATE financial.recurring_pattern SET category_reason=? WHERE recurring_pattern_id=1",
				"가".repeat(500));

		assertThat(scalar("SELECT length(category_reason) FROM financial.recurring_pattern WHERE recurring_pattern_id=1"))
				.isEqualTo("500");
		assertThatThrownBy(() -> update(
				"UPDATE financial.recurring_pattern SET category_reason=? WHERE recurring_pattern_id=1",
				"가".repeat(501)))
				.isInstanceOfSatisfying(SQLException.class,
						error -> assertThat(error.getSQLState())
								.as("22001 string_data_right_truncation — 앱 레이어에서 먼저 잘라야 한다")
								.isEqualTo("22001"));
	}

	private Flyway flyway(String target) {
		return Flyway.configure()
				.dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
				.schemas("financial").defaultSchema("financial").table("flyway_schema_history_financial")
				.locations("classpath:db/migration").target(target).load();
	}

	private Connection connection() throws SQLException {
		return DriverManager.getConnection(
				POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
	}

	private String scalar(String sql) throws SQLException {
		try (var c = connection(); var statement = c.createStatement(); var rows = statement.executeQuery(sql)) {
			assertThat(rows.next()).isTrue();
			return rows.getString(1);
		}
	}

	private void update(String sql, Object value) throws SQLException {
		try (var c = connection(); var statement = c.prepareStatement(sql)) {
			statement.setObject(1, value);
			assertThat(statement.executeUpdate()).isEqualTo(1);
		}
	}

	private void assertCheckViolation(String sql, Object value) {
		assertThatThrownBy(() -> update(sql, value)).isInstanceOfSatisfying(SQLException.class,
				error -> assertThat(error.getSQLState()).isEqualTo("23514"));
	}
}
