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
}
