package com.ssafy.apseogage.auth.auth.application;

import com.ssafy.apseogage.auth.auth.domain.AppUser;
import com.ssafy.apseogage.auth.auth.domain.AuthIdentity;
import com.ssafy.apseogage.auth.auth.domain.AuthProvider;
import com.ssafy.apseogage.auth.auth.domain.IdentityLinkStatus;
import com.ssafy.apseogage.auth.auth.domain.RefreshToken;
import com.ssafy.apseogage.auth.auth.domain.SecretToken;
import com.ssafy.apseogage.auth.auth.domain.UserStatus;
import com.ssafy.apseogage.auth.auth.infrastructure.AppUserRepository;
import com.ssafy.apseogage.auth.auth.infrastructure.AuthIdentityRepository;
import com.ssafy.apseogage.auth.auth.infrastructure.JwtProvider;
import com.ssafy.apseogage.auth.auth.infrastructure.RefreshTokenRepository;
import com.ssafy.apseogage.auth.auth.infrastructure.SessionConfiguration.RefreshTokenTtl;
import com.ssafy.apseogage.auth.common.error.BusinessException;
import com.ssafy.apseogage.auth.common.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그인 세션의 수명 관리 (FR-AUTH-003 · AUTH-03 · AUTH-05 · AUTH-07).
 *
 * <p>세션 = Access Token(30분, 무상태 JWT) + Refresh Token(14일, DB 저장) 한 쌍이다.
 * Access Token 은 서명만으로 검증되므로 서버가 목록을 갖지 않는다. 대신
 * <b>Refresh Token 이 세션의 기준</b>이고, 그것을 끊으면 30분 안에 접근이 멈춘다.
 *
 * <p>Refresh Token 원문은 저장하지 않고 Hash 만 남긴다 (NFR-008). DB 가 새어도
 * 남의 세션을 이어받을 수는 없다.
 *
 * <p>Provider 와 무관하다 — 소셜 로그인(AUTH-04)도 같은 세션을 연다.
 */
@Service
public class SessionService {

	private final RefreshTokenRepository refreshTokenRepository;
	private final AppUserRepository userRepository;
	private final AuthIdentityRepository identityRepository;
	private final JwtProvider jwtProvider;
	private final RefreshTokenTtl refreshTokenTtl;
	private final Clock clock;

	public SessionService(
			RefreshTokenRepository refreshTokenRepository,
			AppUserRepository userRepository,
			AuthIdentityRepository identityRepository,
			JwtProvider jwtProvider,
			RefreshTokenTtl refreshTokenTtl,
			Clock clock) {
		this.refreshTokenRepository = refreshTokenRepository;
		this.userRepository = userRepository;
		this.identityRepository = identityRepository;
		this.jwtProvider = jwtProvider;
		this.refreshTokenTtl = refreshTokenTtl;
		this.clock = clock;
	}

	/** 인증에 성공한 사용자의 새 세션을 연다 (AUTH-02·03·04). */
	@Transactional
	public AuthenticatedSession open(AppUser user) {
		if (user.status() != UserStatus.ACTIVE) {
			throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
		}
		SecretToken secret = SecretToken.generate();
		refreshTokenRepository.save(
				RefreshToken.issue(
						user, secret.hash(), clock.instant(), refreshTokenTtl.value()));
		return session(user, secret.raw());
	}

	/**
	 * Refresh Token 을 소비하고 새 한 쌍을 발급한다 (AUTH-05).
	 *
	 * <p>재발급마다 Refresh Token 도 새로 준다(Rotation). 14일 동안 같은 값을 계속 쓰면
	 * 한 번 새어나간 값이 14일 내내 유효하다.
	 */
	@Transactional
	public AuthenticatedSession rotate(String rawRefreshToken) {
		String requestedHash = SecretToken.hashOf(rawRefreshToken);
		String userPublicId = refreshTokenRepository.findUserPublicIdByTokenHash(requestedHash)
				.orElseThrow(() -> new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID));
		AppUser user = lockUser(userPublicId);

		RefreshToken token = refreshTokenRepository.findByTokenHash(requestedHash)
				// UNIQUE(token_hash) 조회로 값은 확인됐지만 상수 시간으로 한 번 더 비교한다.
				.filter(found -> SecretToken.matches(found.tokenHash(), requestedHash))
				.orElseThrow(() -> new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID));
		// 사용자 잠금을 기다리는 동안 만료될 수 있으므로 잠금·재조회 뒤 시각을 읽는다.
		Instant now = clock.instant();

		// 소비·폐기 검사를 만료보다 먼저 한다. 이미 끊어낸 세션이라면 만료 여부는 의미가 없다.
		if (token.isConsumed()) {
			throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
		}
		if (token.isExpired(now)) {
			throw new BusinessException(ErrorCode.REFRESH_TOKEN_EXPIRED);
		}
		if (user.status() != UserStatus.ACTIVE) {
			throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
		}

		token.markUsed(now);
		refreshTokenRepository.save(token);

		SecretToken next = SecretToken.generate();
		refreshTokenRepository.save(RefreshToken.issue(
				user, next.hash(), now, refreshTokenTtl.value()));
		return session(user, next.raw());
	}

	/**
	 * 이 세션 하나만 끊는다 (AUTH-07).
	 *
	 * <p>모르는 Token 이 와도 조용히 성공으로 둔다. 로그아웃은 여러 번 눌려도 같은 결과여야
	 * 하고, "그런 세션 없음"을 알려주면 남의 Token 값을 확인해 주는 셈이 된다.
	 */
	@Transactional
	public void close(String rawRefreshToken) {
		String tokenHash = SecretToken.hashOf(rawRefreshToken);
		var userPublicId = refreshTokenRepository.findUserPublicIdByTokenHash(tokenHash);
		if (userPublicId.isEmpty()) {
			return;
		}
		lockUser(userPublicId.orElseThrow());
		refreshTokenRepository.findByTokenHash(tokenHash)
				.ifPresent(token -> {
					token.revoke(clock.instant());
					refreshTokenRepository.save(token);
				});
	}

	/**
	 * 사용자의 살아 있는 세션을 모두 끊는다.
	 *
	 * <p>비밀번호 재설정처럼 자격증명이 바뀌면 기존 세션을 남겨둘 수 없다 (AUTH-14 §5).
	 * 호출자의 트랜잭션에 참여하므로 비밀번호 변경과 함께 커밋되거나 함께 취소된다.
	 *
	 * @return 끊어낸 세션 수
	 */
	@Transactional
	public int closeAll(AppUser user) {
		AppUser lockedUser = lockUser(user.publicId().value());
		List<RefreshToken> live =
				refreshTokenRepository.findByUserAndUsedAtIsNullAndRevokedAtIsNull(lockedUser);
		Instant now = clock.instant();
		live.forEach(token -> token.revoke(now));
		refreshTokenRepository.saveAll(live);
		return live.size();
	}

	/** 연결된 로그인 수단 (AUTH-03 응답의 linkedProviders). */
	private List<AuthProvider> linkedProviders(AppUser user) {
		return identityRepository.findByUserAndLinkStatus(user, IdentityLinkStatus.LINKED).stream()
				.map(AuthIdentity::provider)
				.distinct()
				.toList();
	}

	private AppUser lockUser(String publicId) {
		return userRepository.findByPublicIdForUpdate(publicId)
				.orElseThrow(() -> new IllegalStateException("인증 사용자를 찾을 수 없습니다."));
	}

	private AuthenticatedSession session(AppUser user, String rawRefreshToken) {
		return new AuthenticatedSession(
				jwtProvider.createAccessToken(user.publicId()),
				rawRefreshToken,
				jwtProvider.accessTtl(),
				user.publicId(),
				user.email(),
				user.displayName(),
				linkedProviders(user));
	}
}
