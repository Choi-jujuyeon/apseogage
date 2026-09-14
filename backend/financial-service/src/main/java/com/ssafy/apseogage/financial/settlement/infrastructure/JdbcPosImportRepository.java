package com.ssafy.apseogage.financial.settlement.infrastructure;

import com.ssafy.apseogage.financial.common.error.BusinessException;
import com.ssafy.apseogage.financial.common.error.ErrorCode;
import com.ssafy.apseogage.financial.integration.domain.NormalizedPosDailySales;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Financial Batch용 POS 저장. 호출 서비스의 한 트랜잭션 안에서만 사용한다. */
@Repository
public class JdbcPosImportRepository {

	private final JdbcTemplate jdbc;

	public JdbcPosImportRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

	public record FileContext(long dataSourceId, String fileType, String sourceType, String status,
			String connectionStatus, String fileHash, String storageLocation) { }

	public FileContext lockFile(long businessId, long storeId, long importId) {
		return jdbc.query("""
			SELECT f.data_source_id, f.file_type, d.source_type, f.status, d.connection_status, f.file_hash, f.storage_location
			FROM financial.import_file f JOIN financial.data_source d ON d.data_source_id=f.data_source_id
			WHERE f.import_file_id=? AND f.business_id=? AND f.store_id=? AND d.business_id=? AND d.store_id=?
			FOR UPDATE OF d, f
			""", (rs, n) -> new FileContext(rs.getLong("data_source_id"), rs.getString("file_type"),
				rs.getString("source_type"), rs.getString("status"), rs.getString("connection_status"),
				rs.getString("file_hash"), rs.getString("storage_location")),
			importId, businessId, storeId, businessId, storeId).stream().findFirst().orElseThrow(BusinessException::notFound);
	}

	public boolean insertIfNew(FileContext file, long businessId, long storeId, long importId,
			NormalizedPosDailySales row, String fingerprint, String payloadHash, OffsetDateTime now) {
		var existing = jdbc.query("""
			SELECT business_id, gross_sales_amount, cancel_amount, refund_amount, net_sales_amount, order_count,
			is_business_day, source_record_id FROM financial.pos_daily_sales
			WHERE business_id=? AND data_source_id=? AND store_id=? AND sales_date=? AND payment_method=?
			FOR UPDATE
			""", (rs, n) -> rs.getLong("business_id") == businessId && rs.getLong("gross_sales_amount") == row.grossSalesAmount()
				&& rs.getLong("cancel_amount") == row.cancelAmount() && rs.getLong("refund_amount") == row.refundAmount()
				&& rs.getLong("net_sales_amount") == row.netSalesAmount() && rs.getInt("order_count") == row.orderCount()
				&& rs.getBoolean("is_business_day") == row.businessDay() && rs.getObject("source_record_id") != null,
			businessId, file.dataSourceId(), storeId, row.salesDate(), row.paymentMethod().name());
		if (!existing.isEmpty()) {
			if (!existing.getFirst()) throw conflict();
			return false;
		}

		var sourceIds = jdbc.query("""
			INSERT INTO financial.source_record
			(data_source_id,business_id,store_id,import_file_id,source_fingerprint,record_type,received_at,
			payload_location,payload_hash,record_status,created_at,updated_at)
			VALUES (?,?,?,?,?,'POS_SALE',?,?,?,'NORMALIZED',?,?)
			ON CONFLICT DO NOTHING RETURNING source_record_id
			""", (rs, n) -> rs.getLong(1), file.dataSourceId(), businessId, storeId, importId, fingerprint,
			now, file.storageLocation(), payloadHash, now, now);
		if (sourceIds.isEmpty()) throw conflict();

		int inserted = jdbc.update("""
			INSERT INTO financial.pos_daily_sales
			(sales_date,day_of_week,is_business_day,payment_method,gross_sales_amount,cancel_amount,refund_amount,
			net_sales_amount,order_count,created_at,updated_at,business_id,data_source_id,source_record_id,store_id)
			VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
			ON CONFLICT (data_source_id,store_id,sales_date,payment_method) DO NOTHING
			""", row.salesDate(), row.salesDate().getDayOfWeek().name(), row.businessDay(), row.paymentMethod().name(),
			row.grossSalesAmount(), row.cancelAmount(), row.refundAmount(), row.netSalesAmount(), row.orderCount(),
			now, now, businessId, file.dataSourceId(), sourceIds.getFirst(), storeId);
		if (inserted != 1) throw conflict();
		return true;
	}

	private static BusinessException conflict() {
		return new BusinessException(ErrorCode.DUPLICATE_IMPORT, "같은 매장·일자·결제수단의 기존 매출과 충돌합니다. 원본을 확인해 주세요.");
	}
}
