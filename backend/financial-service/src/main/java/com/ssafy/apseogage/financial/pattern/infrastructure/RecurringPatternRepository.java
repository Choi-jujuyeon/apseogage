package com.ssafy.apseogage.financial.pattern.infrastructure;

import com.ssafy.apseogage.financial.pattern.domain.Direction;
import com.ssafy.apseogage.financial.pattern.domain.Frequency;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecurringPatternRepository extends JpaRepository<RecurringPatternEntity, Long> {

	/**
	 * 공개 식별자로 찾는다.
	 *
	 * <p>{@code REC-02}·{@code REC-03} 이 후보를 가리키는 방법이다. 내부 PK 를 URL 에
	 * 노출하지 않는다 (API 공통규약 §5).
	 */
	Optional<RecurringPatternEntity> findByPublicId(String publicId);

	/**
	 * 동일성 키로 찾는다 — 재동기화가 같은 후보를 다시 만들지 않게 한다.
	 *
	 * <p>키는 {@code (businessId, storeId, direction, merchantNameNormalized, frequency)}
	 * 다 ({@code CandidateKey}). 같은 키가 이미 있으면 새로 만들지 않고 갱신한다.
	 * 그러지 않으면 동기화할 때마다 같은 임대료가 새 후보로 떠서 사용자가 같은 확인을
	 * 반복한다.
	 *
	 * <p>{@code storeId} 는 {@code NULL} 일 수 있고 <b>{@code NULL} 과 특정 매장은 서로
	 * 다른 키</b>다 — 사업자 공용 임대료와 매장 임대료는 다른 반복이다. SQL 에서
	 * {@code = NULL} 은 참이 되지 않으므로 두 경우를 나눠 쓴다.
	 */
	@Query("""
			SELECT p FROM RecurringPatternEntity p
			 WHERE p.businessId = :businessId
			   AND (:storeId IS NULL AND p.storeId IS NULL OR p.storeId = :storeId)
			   AND p.direction = :direction
			   AND p.merchantNameNormalized = :merchantNameNormalized
			   AND p.frequency = :frequency
			""")
	Optional<RecurringPatternEntity> findByCandidateKey(
			@Param("businessId") long businessId,
			@Param("storeId") Long storeId,
			@Param("direction") Direction direction,
			@Param("merchantNameNormalized") String merchantNameNormalized,
			@Param("frequency") Frequency frequency);
}
