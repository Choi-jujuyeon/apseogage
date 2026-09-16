package com.ssafy.apseogage.financial.twin.infrastructure;

import com.ssafy.apseogage.financial.twin.domain.TwinScope;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

/** BE-019: 계산 입력의 변화만 감지한다. 조회 시각·재수집 시각·메모는 버전 증가 사유가 아니다. */
@Repository
public class TwinInputStateReader {
    private final JdbcClient jdbc;
    private final ObjectMapper json;

    public TwinInputStateReader(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public record State(String fingerprint, String components, String accounts) {}

    public State read(TwinScope scope) {
        // 행 순서와 timestamp 표현을 고정한다. 계좌번호·거래 상대방·설명 원문은 읽지 않는다.
        String accounts = rows(scope, """
                SELECT a.financial_account_id AS id, a.current_balance AS amount
                FROM financial.financial_account a WHERE a.verification_status = 'VERIFIED'
                """, "a", "a.financial_account_id");
        String flows = rows(scope, """
                SELECT e.cash_flow_event_id AS id, e.event_type, e.direction, e.amount, e.flow_status,
                       e.category, e.occurred_at AT TIME ZONE 'UTC' AS occurred_at,
                       e.expected_at AT TIME ZONE 'UTC' AS expected_at, e.affects_cash_balance, e.source_type,
                       e.classification_source
                FROM financial.cash_flow_event e WHERE e.is_excluded = FALSE
                """, "e", "e.cash_flow_event_id");
        String corrections = rows(scope, """
                SELECT e.cash_flow_event_id AS id, e.category, e.is_excluded, e.user_confirmed
                FROM financial.cash_flow_event e WHERE e.classification_source = 'USER_INPUT'
                """, "e", "e.cash_flow_event_id");
        String patterns = rows(scope, """
                SELECT p.recurring_pattern_id AS id, p.public_id,
                       COALESCE(p.confirmed_category, p.suggested_category) AS category,
                       p.direction, p.frequency, p.interval_value,
                       COALESCE(p.confirmed_amount, p.average_amount) AS amount, p.expected_day,
                       p.pattern_status, (p.created_at AT TIME ZONE 'Asia/Seoul')::date AS effective_from,
                       p.ends_at AS effective_to
                FROM financial.recurring_pattern p WHERE p.pattern_status IN ('CONFIRMED', 'MODIFIED')
                """, "p", "p.recurring_pattern_id");
        String settlements = rows(scope, """
                SELECT s.settlement_expectation_id AS id, s.settlement_status
                FROM financial.settlement_expectation s WHERE s.settlement_status = 'PENDING'
                """, "s", "s.settlement_expectation_id");
        Map<String, String> components = new TreeMap<>();
        components.put("accounts", hash(accounts));
        components.put("flows", hash(flows));
        components.put("corrections", hash(corrections));
        components.put("patterns", hash(patterns));
        components.put("settlements", hash(settlements));
        String encoded = json.writeValueAsString(components);
        return new State(hash(encoded), encoded, accounts);
    }

    public String reason(String previousComponents, State current) {
        if (previousComponents == null) return "INITIAL_SYNC";
        var before = json.readTree(previousComponents);
        var after = json.readTree(current.components());
        if (!before.path("patterns").equals(after.path("patterns"))
                || !before.path("corrections").equals(after.path("corrections"))) return "USER_CORRECTION";
        if (!before.path("settlements").equals(after.path("settlements"))) return "RECONCILIATION";
        return "INCREMENTAL_SYNC";
    }

    private String rows(TwinScope scope, String select, String alias, String order) {
        String query = "SELECT COALESCE(jsonb_agg(to_jsonb(inputs) ORDER BY inputs.id), '[]'::jsonb)::text FROM ("
                + select + " AND " + alias + ".business_id = :businessId AND (CAST(:storeId AS BIGINT) IS NULL OR "
                + alias + ".store_id = :storeId OR " + alias + ".store_id IS NULL) ORDER BY " + order + ") inputs";
        return jdbc.sql(query).param("businessId", scope.businessId()).param("storeId", scope.storeId())
                .query(String.class).single();
    }

    private static String hash(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 is required", unavailable);
        }
    }
}
