package com.ssafy.apseogage.auth.auth.infrastructure;

import com.ssafy.apseogage.auth.auth.domain.AppUser;
import com.ssafy.apseogage.auth.auth.domain.PasswordResetToken;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

	/** {@code UNIQUE(token_hash)} 라 결과는 최대 한 건이다. */
	Optional<PasswordResetToken> findByTokenHash(String tokenHash);

	/** 아직 살아 있는 Token. 재발급·재설정 성공 시 한꺼번에 폐기하기 위해 읽는다. */
	List<PasswordResetToken> findByUserAndUsedAtIsNullAndRevokedAtIsNull(AppUser user);
}
