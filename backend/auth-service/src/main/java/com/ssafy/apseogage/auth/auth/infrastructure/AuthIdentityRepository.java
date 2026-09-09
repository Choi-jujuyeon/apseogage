package com.ssafy.apseogage.auth.auth.infrastructure;

import com.ssafy.apseogage.auth.auth.domain.AuthIdentity;
import com.ssafy.apseogage.auth.auth.domain.AuthProvider;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthIdentityRepository extends JpaRepository<AuthIdentity, Long> {

	boolean existsByProviderAndProviderUserId(AuthProvider provider, String providerUserId);

	Optional<AuthIdentity> findByProviderAndProviderUserId(
			AuthProvider provider, String providerUserId);
}
