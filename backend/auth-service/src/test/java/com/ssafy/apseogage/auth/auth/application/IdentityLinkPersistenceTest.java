package com.ssafy.apseogage.auth.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.apseogage.auth.PostgresTestSupport;
import com.ssafy.apseogage.auth.RedisTestSupport;
import com.ssafy.apseogage.auth.auth.application.IdentityVerificationPersistenceTest.StubPortOneClient;
import com.ssafy.apseogage.auth.auth.application.SocialLoginPersistenceTest.StubSocialProviderClient;
import com.ssafy.apseogage.auth.auth.infrastructure.AppUserRepository;
import com.ssafy.apseogage.auth.auth.infrastructure.AuthIdentityRepository;
import com.ssafy.apseogage.auth.common.error.BusinessException;
import com.ssafy.apseogage.auth.common.error.ErrorCode;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * 계정 연결·해제가 실제 PostgreSQL·Redis 에 남기는 것 (AUTH-10 · AUTH-12).
 *
 * <p>보려는 것은 완료 기준 그 자체다 — <b>연결 뒤 어느 수단으로 로그인해도 같은
 * 사용자</b>(FR-AUTH-008), 같은 provider 는 UNIQUE 가 막는다, 해제한 수단으로는 로그인이
 * 안 되고 다시 오면 <b>새 계정</b>이다, 마지막 수단은 남는다.
 */
@SpringBootTest(properties = "apseogage.auth.identity.ci-pepper=test-pepper-9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11")
@ActiveProfiles("test")
@Import({PostgresTestSupport.class, RedisTestSupport.class,
		IdentityVerificationPersistenceTest.StubPortOne.class,
		SocialLoginPersistenceTest.StubProvider.class})
class IdentityLinkPersistenceTest {

	private static final String REQUEST_ID = "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11";
	private static final String PASSWORD = "Example!2026";

	@Autowired
	private IdentityLinkService identityLinkService;
	@Autowired
	private IdentityVerificationService identityVerificationService;
	@Autowired
	private LocalAuthService localAuthService;
	@Autowired
	private SocialAuthService socialAuthService;
	@Autowired
	private SessionService sessionService;
	@Autowired
	private AppUserRepository userRepository;
	@Autowired
	private AuthIdentityRepository authIdentityRepository;
	@Autowired
	private StubPortOneClient portOne;
	@Autowired
	private StubSocialProviderClient social;

	@BeforeEach
	void reset() {
		portOne.reset();
		social.reset();
	}

	@Test
	@DisplayName("연결 뒤 소셜로 로그인하면 기존(LOCAL) 사용자 세션이 열린다 — FR-AUTH-008")
	void socialLoginResolvesToLinkedUser() {
		String ci = unique("ci");
		long existing = signupLocal();
		String existingPublicId = publicId(existing);
		verify(existing, ci);

		SocialProfile kakao = new SocialProfile(unique("kakao"), null, "카카오사장");
		AuthenticatedSession newcomerSession = socialLogin(kakao);
		long newcomer = internalId(newcomerSession);
		String iv = verify(newcomer, ci);

		IdentityLinkResult result =
				identityLinkService.link(newcomer, iv, existingPublicId, true, REQUEST_ID);

		assertThat(result.userId()).isEqualTo(existingPublicId);
		assertThat(result.linkedProvider()).isEqualTo("KAKAO");
		assertThat(result.identities()).extracting(LinkedIdentities.Item::provider)
				.containsExactly("LOCAL", "KAKAO");
		// 같은 카카오 계정으로 다시 로그인 → 기존 사용자다.
		assertThat(socialLogin(kakao).userId().value()).isEqualTo(existingPublicId);
		// 호출자(newcomer) 세션은 끊겼다.
		assertThatThrownBy(() -> sessionService.rotate(newcomerSession.refreshToken()))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).errorCode())
				.isEqualTo(ErrorCode.REFRESH_TOKEN_INVALID);
		// 재요청은 두 번 옮기지 않는다.
		assertError(() -> identityLinkService.link(newcomer, iv, existingPublicId, true, REQUEST_ID),
				ErrorCode.VERIFICATION_NOT_FOUND);
	}

	@Test
	@DisplayName("대상에 같은 provider 가 있으면 ALREADY_LINKED 고 수단은 그대로다")
	void sameProviderCannotBeMoved() {
		String ci = unique("ci");
		long existing = signupLocal();
		verify(existing, ci);
		long another = signupLocal();
		String iv = verify(another, ci);

		assertError(() -> identityLinkService.link(another, iv, publicId(existing), true, REQUEST_ID),
				ErrorCode.ALREADY_LINKED);

		assertThat(authIdentityRepository.findByUserOrderByLinkedAtAsc(user(another))).hasSize(1);
		assertThat(authIdentityRepository.findByUserOrderByLinkedAtAsc(user(existing))).hasSize(1);
	}

	@Test
	@DisplayName("해제한 소셜 수단으로 다시 로그인하면 새 계정이다 — 해제 전 사용자로 들어가지 않는다")
	void unlinkedSocialIdentityDoesNotLogInToOldUser() {
		String ci = unique("ci");
		long existing = signupLocal();
		String existingPublicId = publicId(existing);
		verify(existing, ci);
		SocialProfile kakao = new SocialProfile(unique("kakao"), null, "카카오사장");
		long newcomer = internalId(socialLogin(kakao));
		identityLinkService.link(newcomer, verify(newcomer, ci), existingPublicId, true, REQUEST_ID);

		String kakaoId = identityLinkService.list(existing).identities().stream()
				.filter(item -> item.provider().equals("KAKAO"))
				.findFirst().orElseThrow().authIdentityId();
		IdentityUnlinkResult unlinked = identityLinkService.unlink(
				existing, kakaoId, new Reauth("PASSWORD", PASSWORD, null), REQUEST_ID);

		assertThat(unlinked.remainingIdentities()).isEqualTo(1);
		assertThat(socialLogin(kakao).userId().value()).isNotEqualTo(existingPublicId);
	}

	@Test
	@DisplayName("마지막 수단은 비밀번호가 맞아도 남는다. 비밀번호가 틀리면 REAUTH_REQUIRED")
	void lastIdentityStaysAndWrongPasswordIsRejected() {
		long existing = signupLocal();
		String localId = identityLinkService.list(existing).identities().get(0).authIdentityId();

		assertError(() -> identityLinkService.unlink(
						existing, localId, new Reauth("PASSWORD", "wrong-" + PASSWORD, null), REQUEST_ID),
				ErrorCode.REAUTH_REQUIRED);
		assertError(() -> identityLinkService.unlink(
						existing, localId, new Reauth("PASSWORD", PASSWORD, null), REQUEST_ID),
				ErrorCode.LAST_IDENTITY_NOT_REMOVABLE);

		LinkedIdentities list = identityLinkService.list(existing);
		assertThat(list.identities()).hasSize(1);
		assertThat(list.identities().get(0).removable()).isFalse();
		assertThat(list.identityVerified()).isFalse();
	}

	// ── helpers ────────────────────────────────────────────────

	private long signupLocal() {
		AuthenticatedSession session = localAuthService.signup(
				unique("owner") + "@example.com", PASSWORD, "김사장", true);
		return internalId(session);
	}

	private AuthenticatedSession socialLogin(SocialProfile profile) {
		social.willReturn(profile);
		return socialAuthService.login("KAKAO", "code", "https://app.example.com/cb").session();
	}

	/** 본인인증을 발급·검증까지 마친 식별자. */
	private String verify(long userId, String ci) {
		portOne.willVerify(ci);
		String iv = identityVerificationService
				.start(userId, UUID.randomUUID().toString(), "ACCOUNT_LINK")
				.identityVerificationId();
		identityVerificationService.verify(userId, iv, REQUEST_ID);
		return iv;
	}

	private long internalId(AuthenticatedSession session) {
		return userRepository.findByPublicId(session.userId().value()).orElseThrow().internalId();
	}

	private String publicId(long userId) {
		return user(userId).publicId().value();
	}

	private com.ssafy.apseogage.auth.auth.domain.AppUser user(long userId) {
		return userRepository.findById(userId).orElseThrow();
	}

	private static void assertError(Runnable call, ErrorCode expected) {
		assertThatThrownBy(call::run)
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).errorCode())
				.isEqualTo(expected);
	}

	private static String unique(String prefix) {
		return prefix + "-" + UUID.randomUUID().toString().replace("-", "");
	}
}
