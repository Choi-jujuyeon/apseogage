package com.ssafy.apseogage.auth.auth.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.auth.PostgresTestSupport;
import com.ssafy.apseogage.auth.auth.domain.AuthProvider;
import com.ssafy.apseogage.auth.auth.infrastructure.AppUserRepository;
import com.ssafy.apseogage.auth.auth.infrastructure.AuthIdentityRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestSupport.class)
@Transactional
class LocalAuthPersistenceTest {

	@Autowired
	private LocalAuthService localAuthService;

	@Autowired
	private AppUserRepository userRepository;

	@Autowired
	private AuthIdentityRepository identityRepository;

	@Test
	void signupPersistsHashedPasswordAndLoginReturnsSamePublicUser() {
		String rawPassword = "Example!2026";
		long usersBefore = userRepository.count();

		AuthenticatedSession signup = localAuthService.signup(
				" Owner@Example.COM ", rawPassword, "김사장", true);

		assertThat(signup.userId().value()).startsWith("usr_");
		assertThat(signup.email()).isEqualTo("owner@example.com");
		assertThat(userRepository.count()).isEqualTo(usersBefore + 1);

		var identity = identityRepository.findByProviderAndProviderUserId(
				AuthProvider.LOCAL, "owner@example.com").orElseThrow();
		assertThat(identity.passwordHash())
				.startsWith("$2")
				.doesNotContain(rawPassword);

		AuthenticatedSession login = localAuthService.login(
				"owner@example.com", rawPassword);
		assertThat(login.userId()).isEqualTo(signup.userId());
		assertThat(login.accessToken()).isNotBlank();
	}
}
