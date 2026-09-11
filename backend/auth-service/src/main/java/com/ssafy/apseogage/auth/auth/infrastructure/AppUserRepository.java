package com.ssafy.apseogage.auth.auth.infrastructure;

import com.ssafy.apseogage.auth.auth.domain.AppUser;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

	/**
	 * 한 사용자의 자격증명 변경과 세션 발급을 직렬화하는 공통 잠금점이다.
	 *
	 * <p>Identity나 Token 행만 잠그면 아직 Token 행이 없는 최초 발급 경합을 막을 수 없다.
	 * 모든 인증 변경이 항상 존재하는 {@code app_user} 행을 먼저 잠그도록 한다.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from AppUser u where u.publicId = :publicId")
	Optional<AppUser> findByPublicIdForUpdate(@Param("publicId") String publicId);

	/**
	 * 잠그지 않고 읽는다 — 사업장·권한 조회처럼 사용자를 바꾸지 않는 경로용이다.
	 *
	 * <p>권한 조회(AUTH-I01)는 모든 요청 경로에 있으므로 여기서 행을 잠그면
	 * 그 사용자의 인증 변경과 서로 기다리게 된다.
	 */
	Optional<AppUser> findByPublicId(String publicId);

	/**
	 * {@link #findByPublicIdForUpdate} 와 같은 잠금이되 내부 PK 로 찾는다.
	 *
	 * <p>사업장 생성(BIZ-01)은 Gateway 가 판정해 넘긴 {@code X-User-Id}(숫자, §13.2)로
	 * 들어오므로 공개 ID 로 한 번 더 조회할 이유가 없다.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from AppUser u where u.userId = :userId")
	Optional<AppUser> findByIdForUpdate(@Param("userId") long userId);
}
