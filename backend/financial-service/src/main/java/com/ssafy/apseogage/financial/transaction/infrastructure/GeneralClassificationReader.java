package com.ssafy.apseogage.financial.transaction.infrastructure;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
public class GeneralClassificationReader {
    public record Evidence(String id, String eventType, String sourceType, String direction, String category,
        String source, boolean confirmed, String description, String memo, long version, String updatedAt) {}
    private final JdbcClient jdbc;
    public GeneralClassificationReader(JdbcClient jdbc) { this.jdbc = jdbc; }
    public Optional<Evidence> find(long businessId, long storeId, String id) {
        return jdbc.sql("""
            SELECT public_id, event_type, source_type, direction, category, classification_source,
                   user_confirmed, description, memo, classification_version, updated_at::text updated
              FROM financial.cash_flow_event
             WHERE business_id = :business AND store_id = :store AND public_id = :id
               AND flow_status = 'OBSERVED' AND event_type IN ('BANK_TRANSACTION', 'POS_SALE')
               AND is_excluded = false
            """).param("business", businessId).param("store", storeId).param("id", id)
            .query((rs, n) -> new Evidence(rs.getString("public_id"), rs.getString("event_type"),
                rs.getString("source_type"), rs.getString("direction"), rs.getString("category"),
                rs.getString("classification_source"), rs.getBoolean("user_confirmed"),
                rs.getString("description"), rs.getString("memo"), rs.getLong("classification_version"), rs.getString("updated")))
            .optional();
    }
}
