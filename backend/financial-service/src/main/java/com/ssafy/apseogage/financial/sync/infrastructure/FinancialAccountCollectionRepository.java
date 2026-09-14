package com.ssafy.apseogage.financial.sync.infrastructure;

import com.ssafy.apseogage.financial.datasource.infrastructure.FinancialAccountEntity;
import java.time.Instant;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 수집 결과를 {@code financial_account} 에 반영한다. <b>워커 전용이다.</b>
 *
 * <p>분리 근거는 {@link DataSourceCollectionRepository} 와 같다 — BE-003 의
 * {@code FinancialAccountRepository} 는 DS-06·DS-08 의 사용자 요청 경로이고,
 * 여기는 백그라운드 갱신이라 경합 조건과 실패 처리가 다르다.
 *
 * <h2>{@code last_synced_at} 이 WHERE 에 있는 이유</h2>
 * lease 가 만료돼 복구된 뒤 <b>죽은 줄 알았던 이전 워커가 살아 돌아올 수 있다.</b>
 * {@code sync_job} 쪽은 {@code (worker_id, attempt_no)} 로 그 쓰기를 거부하지만,
 * 잔액은 그 검사 밖이다. {@code last_synced_at} 단조 증가 조건이 그 자리를 대신한다 —
 * 더 최근에 갱신된 잔액을 옛 조회 결과로 덮지 않는다.
 *
 * <p>잔액은 <b>시점 값</b>이라 이 보호가 특히 중요하다. 거래는 유니크가 중복을 막지만
 * 잔액은 그냥 덮어써지고, 틀린 잔액은 Twin 입력으로 들어가 그 위의 분석을 전부 흔든다.
 */
public interface FinancialAccountCollectionRepository
		extends Repository<FinancialAccountEntity, Long> {

	/**
	 * 현재 잔액과 수집 시각을 반영한다.
	 *
	 * <p>{@code current_balance} 는 원 단위 정수다 (금액 규약).
	 *
	 * @param syncedAt 이 잔액을 <b>조회한</b> 시각. 반영한 시각이 아니다 — 늦게 도착한
	 *     옛 조회를 거르려면 값의 나이가 기준이어야 한다
	 * @return 1 이면 반영됨. <b>0 은 정상이다</b> — 더 최근 값이 이미 기록됐거나
	 *     타 사업장 계좌다. 호출자는 로그만 남기고 Job 을 실패시키지 않는다
	 */
	@Modifying(clearAutomatically = true)
	@Query("""
			UPDATE FinancialAccountEntity a
			   SET a.currentBalance = :balance,
			       a.lastSyncedAt = :syncedAt,
			       a.updatedAt = :now
			 WHERE a.financialAccountId = :financialAccountId
			   AND a.businessId = :businessId
			   AND (a.lastSyncedAt IS NULL OR a.lastSyncedAt < :syncedAt)
			""")
	int recordBalance(@Param("businessId") long businessId,
			@Param("financialAccountId") long financialAccountId, @Param("balance") long balance,
			@Param("syncedAt") Instant syncedAt, @Param("now") Instant now);
}
