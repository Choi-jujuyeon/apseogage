package com.ssafy.apseogage.financial.datasource.infrastructure;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** {@code account_verification} 조회와 <b>일회 소비</b>. */
public interface AccountVerificationRepository extends Repository<AccountVerificationEntity, Long> {

	/**
	 * 판정에 쓸 검증행. <b>{@code businessId} 와 {@code userId} 를 둘 다 조건에 넣는다.</b>
	 *
	 * <p>{@code ds.md} DS-04 는 "검증 ID 에 묶인 계좌·사업장·사용자가 현재 요청과 모두
	 * 같은지" 를 요구한다. 사용자 비교를 쿼리 밖에서 하면 그 비교를 빠뜨린 호출이
	 * 남의 검증을 쓴다 — 조건을 여기 박아 두면 빠뜨릴 수 없다.
	 *
	 * <p>비어 있으면 {@code 404} 다. {@code 403} 을 쓰지 않는다 — 그 ID 가 실재한다는
	 * 사실이 새어 나간다 (규약 §2).
	 */
	Optional<AccountVerificationEntity> findByBusinessIdAndRequestedByUserIdAndPublicId(
			long businessId, long requestedByUserId, String publicId);

	/**
	 * 이 계좌가 이미 어떤 소스에 연결돼 있는가 — DS-02 의 중복 판정.
	 *
	 * <p>계좌번호 원문이 아니라 {@code account_identity_hash} 로 본다 (NFR-008).
	 * {@code data_source_id IS NOT NULL} 이 "연결에 쓰였다" 는 뜻이다.
	 *
	 * <p>{@code DISCONNECTED} 소스도 걸린다 (D-9). 해제한 계좌를 DS-02 로 다시 연결하면
	 * 같은 계좌의 거래가 두 {@code data_source} 로 갈라져 이중 집계되므로,
	 * 되살리는 경로는 DS-04 하나로 둔다.
	 */
	boolean existsByBusinessIdAndAccountIdentityHashAndDataSourceIdIsNotNull(
			long businessId, String accountIdentityHash);

	/**
	 * 이 소스가 소비한 검증행 — DS-04 의 "같은 계좌인가" 판정 기준.
	 *
	 * <p>소비는 소스당 한 번이므로 실제로 0..1행이다. {@code findFirst} 로 두는 것은
	 * 재연결이 반복되면 같은 소스에 여러 검증행이 붙기 때문이다. 계좌 fingerprint 는
	 * 그 행들 사이에서 같아야 하므로 어느 것을 봐도 결과가 같다.
	 */
	Optional<AccountVerificationEntity> findFirstByBusinessIdAndDataSourceId(
			long businessId, Long dataSourceId);

	/**
	 * 검증을 <b>한 번만</b> 소비한다. 성공하면 1, 이미 쓰였거나 만료됐으면 0 을 돌려준다.
	 *
	 * <h2>왜 조회 후 setter 가 아니라 조건부 UPDATE 인가</h2>
	 * 읽고 나서 쓰면 그 사이에 다른 트랜잭션이 같은 행을 소비할 수 있다. 같은 검증 ID 로
	 * 동시 요청 2건이 들어오면 <b>둘 다 성공해 DataSource 가 2개</b> 생긴다.
	 * 조건을 UPDATE 의 WHERE 에 두면 DB 가 한 행을 잠그고 순서를 세우므로,
	 * 진 쪽은 {@code 0} 을 받는다 — 그것을 {@code 409} 로 번역한다.
	 *
	 * <p>{@code DDL} 의 {@code account_verification_consumption_ck} 도 같은 불변조건을
	 * 강제하지만 <b>그것에 기대지 않는다.</b> 제약 위반은 예외로 터져 나오고, 예외는
	 * {@code 500} 이 되기 쉽다. 우리가 먼저 걸러 {@code 409} 로 답하고, 제약은 마지막
	 * 방어선으로 남긴다.
	 *
	 * <p>WHERE 절이 제약과 정확히 같은 조건을 갖는다 — {@code verifiedAt IS NOT NULL} 이
	 * 빠지면 UPDATE 가 제약을 건드려 예외가 된다.
	 *
	 * @param dataSourceId 이 검증을 소비한 소스. 제약이 NOT NULL 을 요구한다
	 * @param now 소비 시각. {@code expiresAt} 비교 기준도 이 값이다 — 시계를 두 번 읽지 않는다
	 */
	@Modifying
	@Query("""
			UPDATE AccountVerificationEntity v
			   SET v.usedAt = :now,
			       v.dataSourceId = :dataSourceId,
			       v.updatedAt = :now
			 WHERE v.businessId = :businessId
			   AND v.requestedByUserId = :requestedByUserId
			   AND v.publicId = :publicId
			   AND v.verificationStatus = 'VERIFIED'
			   AND v.verifiedAt IS NOT NULL
			   AND v.usedAt IS NULL
			   AND v.expiresAt > :now
			""")
	int consume(@Param("businessId") long businessId,
			@Param("requestedByUserId") long requestedByUserId,
			@Param("publicId") String publicId,
			@Param("dataSourceId") Long dataSourceId,
			@Param("now") Instant now);
}
