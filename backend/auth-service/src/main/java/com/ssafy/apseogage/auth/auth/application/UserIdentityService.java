package com.ssafy.apseogage.auth.auth.application;

import com.ssafy.apseogage.auth.auth.domain.AppUser;
import com.ssafy.apseogage.auth.auth.domain.AuthIdentity;
import com.ssafy.apseogage.auth.auth.domain.EmailAddress;
import com.ssafy.apseogage.auth.auth.domain.IdentityLinkStatus;
import com.ssafy.apseogage.auth.auth.domain.ProtectedCi;
import com.ssafy.apseogage.auth.auth.domain.UserIdentity;
import com.ssafy.apseogage.auth.auth.infrastructure.AppUserRepository;
import com.ssafy.apseogage.auth.auth.infrastructure.AuthIdentityRepository;
import com.ssafy.apseogage.auth.auth.infrastructure.UserIdentityRepository;
import com.ssafy.apseogage.auth.common.error.BusinessException;
import com.ssafy.apseogage.auth.common.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 확인된 CI 의 저장과 연결 후보 탐색 ({@code core.user_identity}).
 *
 * <p>{@link IdentityVerificationService} 와 나눈 이유는 <b>PortOne 호출을 트랜잭션 밖에
 * 두기 위해서</b>다. 외부 HTTP 를 트랜잭션 안에서 기다리면 그 시간만큼 DB 커넥션이 묶인다.
 * 저쪽이 PortOne 을 부르고, 결과가 나온 뒤 여기 한 번만 들어온다.
 */
@Service
public class UserIdentityService {

	/** 후보는 1건만 본다. 계약의 {@code linkCandidate} 가 객체 하나다 (AUTH-09 §2). */
	private static final Limit ONE_CANDIDATE = Limit.of(1);

	private final UserIdentityRepository userIdentityRepository;
	private final AppUserRepository appUserRepository;
	private final AuthIdentityRepository authIdentityRepository;
	private final Clock clock;

	public UserIdentityService(
			UserIdentityRepository userIdentityRepository,
			AppUserRepository appUserRepository,
			AuthIdentityRepository authIdentityRepository,
			Clock clock) {
		this.userIdentityRepository = userIdentityRepository;
		this.appUserRepository = appUserRepository;
		this.authIdentityRepository = authIdentityRepository;
		this.clock = clock;
	}

	/**
	 * 확인된 CI 를 저장하고 같은 CI 의 다른 계정을 찾는다.
	 *
	 * <p>저장이 먼저다. 이 사용자의 CI 가 남아야 <b>다음 사람</b>이 연결을 시도할 때
	 * 후보로 잡힌다.
	 *
	 * @return CI 가 같은 다른 계정. 없으면 {@code null} — 오류가 아니라 "이 CI 로는 처음"이다
	 */
	@Transactional
	public VerificationOutcome.LinkCandidate recordAndFindCandidate(
			long userId,
			ProtectedCi ci,
			String identityVerificationId,
			Instant verifiedAt,
			String requestId) {

		AppUser user = appUserRepository.findById(userId)
				// JWT 는 유효한데 사용자가 사라졌다 (탈퇴 후 Token 이 아직 살아 있음).
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));

		userIdentityRepository
				.findFirstByUserUserIdAndIdentityTypeOrderByIdentityIdAsc(
						userId, UserIdentity.TYPE_CI)
				.ifPresentOrElse(
						existing -> existing.record(ci, identityVerificationId, verifiedAt, requestId),
						() -> userIdentityRepository.save(UserIdentity.verifiedCi(
								user, ci, identityVerificationId, verifiedAt, requestId,
								clock.instant())));

		return candidateOf(ci, userId);
	}

	private VerificationOutcome.LinkCandidate candidateOf(ProtectedCi ci, long excludedUserId) {
		Optional<UserIdentity> found = userIdentityRepository
				.findOthersByIdentityHash(
						ci.value(), UserIdentity.TYPE_CI, excludedUserId, ONE_CANDIDATE)
				.stream()
				.findFirst();
		if (found.isEmpty()) {
			return null;
		}

		AppUser candidate = found.get().user();
		List<String> providers = authIdentityRepository
				.findByUserAndLinkStatus(candidate, IdentityLinkStatus.LINKED)
				.stream()
				.map(AuthIdentity::provider)
				.map(Enum::name)
				.distinct()
				.sorted()
				.toList();

		return new VerificationOutcome.LinkCandidate(
				candidate.publicId().value(),
				EmailAddress.mask(candidate.email()),
				providers);
	}
}
