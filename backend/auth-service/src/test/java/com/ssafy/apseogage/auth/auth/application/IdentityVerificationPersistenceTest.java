package com.ssafy.apseogage.auth.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.apseogage.auth.PostgresTestSupport;
import com.ssafy.apseogage.auth.RedisTestSupport;
import com.ssafy.apseogage.auth.auth.domain.UserIdentity;
import com.ssafy.apseogage.auth.auth.infrastructure.AppUserRepository;
import com.ssafy.apseogage.auth.auth.infrastructure.UserIdentityRepository;
import com.ssafy.apseogage.auth.common.error.BusinessException;
import com.ssafy.apseogage.auth.common.error.ErrorCode;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

/**
 * 본인인증이 실제 PostgreSQL·Redis 에 남기는 것 (AUTH-08 · AUTH-09).
 *
 * <p>PortOne 만 가짜다. HTTP 경계는 {@code RestPortOneClientTest} 가 따로 본다.
 * 여기서 보려는 것은 <b>CI 행이 늘어나지 않는가</b>와 <b>같은 CI 의 다른 계정을 찾는가</b>다.
 *
 * <p>Redis 를 실제로 띄운다. 발급 기록은 TTL 로 만료되므로 인메모리 대체품으로는
 * "만료되면 404" 를 검증할 수 없다.
 */
@SpringBootTest(properties = "apseogage.portone.ci-pepper=test-pepper-9f1c3a5e")
@ActiveProfiles("test")
@Import({PostgresTestSupport.class, RedisTestSupport.class,
		IdentityVerificationPersistenceTest.StubPortOne.class})
class IdentityVerificationPersistenceTest {

	private static final String REQUEST_ID = "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11";

	@Autowired
	private IdentityVerificationService identityVerificationService;
	@Autowired
	private LocalAuthService localAuthService;
	@Autowired
	private AppUserRepository userRepository;
	@Autowired
	private UserIdentityRepository userIdentityRepository;
	@Autowired
	private StubPortOneClient portOne;

	@BeforeEach
	void resetPortOne() {
		portOne.reset();
	}

	@Test
	@DisplayName("검증에 성공하면 CI 행이 하나 생긴다")
	void storesVerifiedCi() {
		long userId = signup();
		portOne.willVerify(unique("ci"));

		identityVerificationService.verify(userId, issue(userId), REQUEST_ID);

		assertThat(userIdentityRepository
				.findFirstByUserUserIdAndIdentityTypeOrderByIdentityIdAsc(
						userId, UserIdentity.TYPE_CI))
				.isPresent();
	}

	@Test
	@DisplayName("같은 사용자가 다시 인증해도 행이 늘지 않는다")
	void reverificationDoesNotAddRows() {
		long userId = signup();
		String ci = unique("ci");
		portOne.willVerify(ci);

		identityVerificationService.verify(userId, issue(userId), REQUEST_ID);
		long after = userIdentityRepository.count();
		identityVerificationService.verify(userId, issue(userId), REQUEST_ID);

		assertThat(userIdentityRepository.count()).isEqualTo(after);
	}

	@Test
	@DisplayName("같은 CI 를 가진 다른 계정을 후보로 알려준다 (BR-025)")
	void findsAnotherAccountWithTheSameCi() {
		String ci = unique("ci");
		long existing = signup();
		portOne.willVerify(ci);
		identityVerificationService.verify(existing, issue(existing), REQUEST_ID);

		long newcomer = signup();
		VerificationOutcome outcome =
				identityVerificationService.verify(newcomer, issue(newcomer), REQUEST_ID);

		assertThat(outcome.linkable()).isTrue();
		assertThat(outcome.linkCandidate().userId())
				.isEqualTo(userRepository.findById(existing).orElseThrow().publicId().value());
		assertThat(outcome.linkCandidate().providers()).containsExactly("LOCAL");
	}

	/**
	 * CI 는 계정 통합 키다 — {@code UNIQUE (identity_type, identity_hash)}.
	 *
	 * <p>후보를 알려주면서 행까지 만들면 같은 CI 가 두 사람에게 붙는다. 그것이 곧
	 * 동의 없는 병합이다 (BR-025).
	 */
	@Test
	@DisplayName("후보를 알려줄 뿐 두 번째 사용자의 CI 행을 만들지 않는다")
	void doesNotClaimCiAlreadyOwnedByAnotherUser() {
		String ci = unique("ci");
		long existing = signup();
		portOne.willVerify(ci);
		identityVerificationService.verify(existing, issue(existing), REQUEST_ID);
		long rowsAfterFirst = userIdentityRepository.count();

		long newcomer = signup();
		identityVerificationService.verify(newcomer, issue(newcomer), REQUEST_ID);

		assertThat(userIdentityRepository.count()).isEqualTo(rowsAfterFirst);
		assertThat(userIdentityRepository
				.findFirstByUserUserIdAndIdentityTypeOrderByIdentityIdAsc(
						newcomer, UserIdentity.TYPE_CI))
				.isEmpty();
	}

	@Test
	@DisplayName("후보의 이메일은 마스킹해서 준다 — 원문을 주면 수집 수단이 된다")
	void masksCandidateEmail() {
		String ci = unique("ci");
		long existing = signup();
		portOne.willVerify(ci);
		identityVerificationService.verify(existing, issue(existing), REQUEST_ID);

		long newcomer = signup();
		VerificationOutcome outcome =
				identityVerificationService.verify(newcomer, issue(newcomer), REQUEST_ID);

		String candidateEmail = userRepository.findById(existing).orElseThrow().email();
		assertThat(outcome.linkCandidate().maskedEmail())
				.isNotEqualTo(candidateEmail)
				.contains("***")
				.endsWith("@example.com");
	}

	@Test
	@DisplayName("CI 가 다르면 후보가 없다 — 이메일·이름이 닮아도 병합하지 않는다 (BR-026)")
	void differentCiHasNoCandidate() {
		long existing = signup();
		portOne.willVerify(unique("ci"));
		identityVerificationService.verify(existing, issue(existing), REQUEST_ID);

		long newcomer = signup();
		portOne.willVerify(unique("ci"));
		VerificationOutcome outcome =
				identityVerificationService.verify(newcomer, issue(newcomer), REQUEST_ID);

		assertThat(outcome.linkable()).isFalse();
		assertThat(outcome.linkCandidate()).isNull();
	}

	@Test
	@DisplayName("자기 CI 는 자기 후보가 되지 않는다")
	void neverSuggestsSelf() {
		long userId = signup();
		portOne.willVerify(unique("ci"));

		VerificationOutcome outcome =
				identityVerificationService.verify(userId, issue(userId), REQUEST_ID);

		assertThat(outcome.linkable()).isFalse();
	}

	@Test
	@DisplayName("발급하지 않은 식별자로는 검증할 수 없다")
	void rejectsUnknownIdentifier() {
		long userId = signup();

		assertThatThrownBy(() -> identityVerificationService.verify(
				userId, "iv_01JT3K9M7XKPZ9WY2RTBCDEF", REQUEST_ID))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).errorCode())
				.isEqualTo(ErrorCode.VERIFICATION_NOT_FOUND);
	}

	@Test
	@DisplayName("남이 발급한 식별자로는 검증할 수 없다 — 404 다")
	void rejectsAnotherUsersIdentifier() {
		long owner = signup();
		long intruder = signup();
		String identityVerificationId = issue(owner);

		assertThatThrownBy(() -> identityVerificationService.verify(
				intruder, identityVerificationId, REQUEST_ID))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).errorCode())
				.isEqualTo(ErrorCode.VERIFICATION_NOT_FOUND);
	}

	@Test
	@DisplayName("같은 Idempotency-Key 는 같은 식별자를 돌려준다")
	void sameIdempotencyKeyReusesIdentifier() {
		long userId = signup();
		String key = UUID.randomUUID().toString();

		VerificationStart first = identityVerificationService.start(userId, key, "ACCOUNT_LINK");
		VerificationStart second = identityVerificationService.start(userId, key, "ACCOUNT_LINK");

		assertThat(first.created()).isTrue();
		assertThat(second.created()).isFalse();
		assertThat(second.identityVerificationId())
				.isEqualTo(first.identityVerificationId());
	}

	@Test
	@DisplayName("다른 사용자가 같은 키를 써도 서로의 식별자를 받지 않는다")
	void idempotencyKeyIsScopedToUser() {
		String key = UUID.randomUUID().toString();

		VerificationStart mine =
				identityVerificationService.start(signup(), key, "ACCOUNT_LINK");
		VerificationStart theirs =
				identityVerificationService.start(signup(), key, "ACCOUNT_LINK");

		assertThat(theirs.created()).isTrue();
		assertThat(theirs.identityVerificationId())
				.isNotEqualTo(mine.identityVerificationId());
	}

	private long signup() {
		AuthenticatedSession session = localAuthService.signup(
				unique("owner") + "@example.com", "Example!2026", "김사장", true);
		return userRepository.findByPublicId(session.userId().value()).orElseThrow().internalId();
	}

	/** 발급까지 마친 식별자를 준다. 검증 테스트의 준비 단계다. */
	private String issue(long userId) {
		return identityVerificationService
				.start(userId, UUID.randomUUID().toString(), "ACCOUNT_LINK")
				.identityVerificationId();
	}

	private static String unique(String prefix) {
		return prefix + "-" + UUID.randomUUID().toString().replace("-", "");
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class StubPortOne {

		@Bean
		@Primary
		StubPortOneClient stubPortOneClient() {
			return new StubPortOneClient();
		}
	}

	/** 상점 설정은 항상 있다고 본다 — 미설정 분기는 단위 테스트가 본다. */
	static class StubPortOneClient implements PortOneClient {

		private String ci;

		void reset() {
			ci = null;
		}

		void willVerify(String ci) {
			this.ci = ci;
		}

		@Override
		public Verification fetch(String identityVerificationId) {
			return ci == null
					? Verification.failed()
					: Verification.verified(ci, Instant.parse("2026-09-11T03:14:00Z"));
		}

		@Override
		public StoreChannel storeChannel() {
			return new StoreChannel("store-test", "channel-key-test");
		}
	}
}
