package com.ssafy.apseogage.auth.auth.infrastructure;

import com.ssafy.apseogage.auth.auth.domain.UserIdentity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserIdentityRepository extends JpaRepository<UserIdentity, Long> {

	/**
	 * 그 사용자의 확인된 CI 행.
	 *
	 * <p>{@code (user_id, identity_type)} 에 UNIQUE 제약이 없어 동시 검증이 겹치면 2행이 될
	 * 수 있다. 가장 오래된 행을 갱신해 늘어나지 않게 한다 — 판정은 어느 행을 봐도 같다
	 * (Spec 2026-09-11-portone-identity-verification §데이터).
	 */
	Optional<UserIdentity> findFirstByUserUserIdAndIdentityTypeOrderByIdentityIdAsc(
			long userId, String identityType);

	/**
	 * 같은 CI 를 가진 <b>다른</b> 사용자 (AUTH-09 의 {@code linkCandidate}).
	 *
	 * <p>자기 자신은 뺀다. 방금 저장한 자기 CI 가 후보로 잡히면 "나와 나를 연결하라"는
	 * 안내가 나간다.
	 *
	 * <p>사용자당 행이 2개일 수 있으므로 호출자가 사용자 기준으로 중복을 흡수한다.
	 */
	@Query("""
			select ui
			from UserIdentity ui join fetch ui.user
			where ui.identityHash = :identityHash
			  and ui.identityType = :identityType
			  and ui.user.userId <> :excludedUserId
			order by ui.identityId asc
			""")
	List<UserIdentity> findOthersByIdentityHash(
			@Param("identityHash") String identityHash,
			@Param("identityType") String identityType,
			@Param("excludedUserId") long excludedUserId,
			Limit limit);
}
