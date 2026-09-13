package com.ssafy.apseogage.auth.auth.application;

import com.ssafy.apseogage.auth.auth.domain.ProtectedCi;
import com.ssafy.apseogage.auth.common.api.PublicId;
import com.ssafy.apseogage.auth.common.error.BusinessException;
import com.ssafy.apseogage.auth.common.error.ErrorCode;
import com.ssafy.apseogage.auth.common.error.ErrorResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * PortOne V2 본인인증의 시작과 서버 검증 (AUTH-08 · AUTH-09).
 *
 * <p><b>이 서비스는 계정을 연결하지 않는다.</b> "이 사람이 누구인지"를 확인하고, CI 가 같은
 * 기존 계정이 있으면 알려주기만 한다. 연결은 사용자가 동의를 담아 AUTH-10 을 부를 때만
 * 일어난다 (BR-025 · S15P21A308-428).
 *
 * <p><b>Client 가 보낸 결과를 믿지 않는다</b> (FR-AUTH-007). 상태와 CI 는 PortOne 에게
 * 직접 물어 확인한 값만 쓴다. 확인한 결과는 {@link PendingVerificationStore} 에
 * {@code VERIFIED} 로 남긴다 — AUTH-10 이 믿을 서버 측 근거가 그것이다.
 */
@Service
public class IdentityVerificationService {

	private static final Logger log = LoggerFactory.getLogger(IdentityVerificationService.class);

	/** 인증 요청·연결 절차의 유효 시간. 계약이 정한 10분이다 (AUTH-08 §2 · AUTH-09 §2). */
	static final Duration VALIDITY = Duration.ofMinutes(10);

	private static final Set<String> PURPOSES = Set.of("ACCOUNT_LINK", "IDENTITY_CONFIRM");

	private final PortOneClient portOneClient;
	private final PendingVerificationStore pendingStore;
	private final UserIdentityService userIdentityService;
	private final Clock clock;
	private final String ciPepper;

	public IdentityVerificationService(
			PortOneClient portOneClient,
			PendingVerificationStore pendingStore,
			UserIdentityService userIdentityService,
			Clock clock,
			// .env.example 이 이미 정한 CI_HASH_SECRET 을 읽는다 (application.yml 참조).
			@Value("${apseogage.auth.identity.ci-pepper:}") String ciPepper) {
		this.portOneClient = portOneClient;
		this.pendingStore = pendingStore;
		this.userIdentityService = userIdentityService;
		this.clock = clock;
		this.ciPepper = ciPepper;
	}

	/**
	 * AUTH-08. PortOne 을 부르지 않는다 — 식별자는 <b>가맹점이 만들어</b> SDK 에 넘기는
	 * 값이고, {@code storeId}·{@code channelKey} 는 설정에 있다.
	 */
	public VerificationStart start(long userId, String idempotencyKey, String purpose) {
		requireSupported(purpose);
		PortOneClient.StoreChannel storeChannel = portOneClient.storeChannel();

		Optional<PendingVerificationStore.Pending> reused =
				pendingStore.findByIdempotencyKey(userId, idempotencyKey)
						.flatMap(pendingStore::find);
		if (reused.isPresent()) {
			PendingVerificationStore.Pending pending = reused.get();
			if (!pending.purpose().equals(purpose)) {
				// 같은 키를 다른 내용에 썼다 (공통규약 §9). 기존 자원을 돌려주면 클라이언트는
				// 자기가 보낸 purpose 로 발급됐다고 믿는다.
				throw new BusinessException(ErrorCode.IDEMPOTENCY_KEY_REUSED);
			}
			// 같은 키의 재요청이다. 새 자원을 만들지 않는다.
			return new VerificationStart(
					pending.identityVerificationId(),
					storeChannel.storeId(),
					storeChannel.channelKey(),
					pending.expiresAt(),
					false);
		}

		String identityVerificationId =
				PublicId.generate(PublicId.Prefix.IDENTITY_VERIFICATION).value();
		Instant expiresAt = clock.instant().plus(VALIDITY);

		pendingStore.save(PendingVerificationStore.Pending.ready(
				identityVerificationId, userId, purpose, expiresAt));
		pendingStore.rememberIdempotencyKey(
				userId, idempotencyKey, identityVerificationId, expiresAt);

		return new VerificationStart(
				identityVerificationId,
				storeChannel.storeId(),
				storeChannel.channelKey(),
				expiresAt,
				true);
	}

	/**
	 * AUTH-09. PortOne 에 직접 조회해 {@code VERIFIED} 와 CI 를 확인한다.
	 *
	 * <p>이미 {@code VERIFIED} 인 기록이면 PortOne 을 다시 묻지 않고 저장된 결과를 준다 —
	 * 결과는 바뀌지 않고, 재호출마다 외부를 부를 이유가 없다.
	 *
	 * @param requestId 추적용. 저장하는 CI 행에 남긴다 (NFR-024)
	 */
	public VerificationOutcome verify(
			long userId, String identityVerificationId, String requestId) {

		PendingVerificationStore.Pending pending = requirePendingOf(userId, identityVerificationId);
		if (pending.isVerified()) {
			return VerificationOutcome.verified(
					identityVerificationId,
					pending.verifiedAt(),
					userIdentityService.candidateOf(pending.candidateUserId()),
					pending.expiresAt());
		}

		PortOneClient.Verification verification = portOneClient.fetch(identityVerificationId);
		if (!verification.completed()) {
			// 사용자가 아직 인증 창을 마치지 않았다. 다시 물어보면 된다.
			throw new BusinessException(ErrorCode.VERIFICATION_NOT_COMPLETED);
		}
		if (!verification.verified() || verification.ci() == null || verification.ci().isBlank()) {
			// 실패·취소·만료, 그리고 VERIFIED 인데 CI 가 없는 경우.
			// CI 없이는 누구인지 확정할 수 없고, 빈 값을 저장하면 서로 다른 사람이 묶인다.
			log.info("본인인증이 성립하지 않았다 identityVerificationId={} verified={}",
					identityVerificationId, verification.verified());
			throw new BusinessException(ErrorCode.VERIFICATION_FAILED);
		}

		ProtectedCi ci = protect(verification.ci());
		Instant verifiedAt = verification.verifiedAt() == null
				? clock.instant() : verification.verifiedAt();

		// 기록하기 전에 본다. 기록은 "이 사용자의 다른 CI" 를 새 값으로 덮어쓰므로, 그 뒤에는
		// "원래 내 CI 였는가" 를 알 수 없다. 이 값이 AUTH-12 재인증의 근거다 — 탈취한
		// 세션으로 남의 계정에 자기 CI 를 인증해 넣고 재인증을 통과하는 길을 막는다.
		boolean ownCiConfirmed = userIdentityService.isOwnCi(userId, ci);
		VerificationOutcome.LinkCandidate candidate =
				recordOrJoinRace(userId, ci, identityVerificationId, verifiedAt, requestId);

		Instant linkExpiresAt = clock.instant().plus(VALIDITY);
		pendingStore.save(pending.verified(
				verifiedAt, candidate == null ? null : candidate.userId(), linkExpiresAt,
				ownCiConfirmed));

		return VerificationOutcome.verified(
				identityVerificationId, verifiedAt, candidate, linkExpiresAt);
	}

	/**
	 * 같은 CI 로 동시에 두 요청이 들어오면 둘 다 "없음"을 보고 만들려 하고
	 * {@code UNIQUE (identity_type, identity_hash)} 가 하나를 거절한다. 거절된 쪽은
	 * <b>오류가 아니라</b> 한 번 다시 읽는다 — 그때는 결정적으로 "내 것"(더블클릭) 또는
	 * "남의 것"(연결 후보) 분기에 떨어진다. {@code SocialAuthService.createOrJoinRace}
	 * 와 같은 판단이다.
	 *
	 * <p>트랜잭션 밖에서 잡아야 한다. 안에서 잡으면 rollback-only 라 재조회가 안 된다.
	 */
	private VerificationOutcome.LinkCandidate recordOrJoinRace(
			long userId,
			ProtectedCi ci,
			String identityVerificationId,
			Instant verifiedAt,
			String requestId) {
		try {
			return userIdentityService.recordAndFindCandidate(
					userId, ci, identityVerificationId, verifiedAt, requestId);
		} catch (DataIntegrityViolationException race) {
			log.info("CI 저장 경합 — 다시 읽는다 identityVerificationId={}", identityVerificationId);
			return userIdentityService.recordAndFindCandidate(
					userId, ci, identityVerificationId, verifiedAt, requestId);
		}
	}

	/**
	 * 없는·만료된·<b>남의</b> 식별자를 하나로 합쳐 {@code 404} 다.
	 *
	 * <p>소유자가 다를 때 {@code 403} 을 주면 그 식별자가 존재한다는 것을 알려준다
	 * (공통규약 §2).
	 */
	private PendingVerificationStore.Pending requirePendingOf(
			long userId, String identityVerificationId) {
		return pendingStore.find(identityVerificationId)
				.filter(pending -> pending.userId() == userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.VERIFICATION_NOT_FOUND));
	}

	private ProtectedCi protect(String rawCi) {
		try {
			return ProtectedCi.of(rawCi, ciPepper);
		} catch (IllegalStateException notConfigured) {
			// pepper 가 없거나 짧다. 보호 없이 CI 를 저장하느니 기능을 멈춘다 (NFR-032).
			// 사용자가 할 수 있는 일이 없으므로 소셜 제공자 미설정과 같이 502 다.
			log.error("CI_HASH_SECRET 이 없거나 짧아 CI 를 저장할 수 없다");
			throw new BusinessException(ErrorCode.PORTONE_UNAVAILABLE);
		}
	}

	private static void requireSupported(String purpose) {
		if (purpose == null || !PURPOSES.contains(purpose)) {
			throw new BusinessException(
					ErrorCode.VALIDATION_ERROR,
					List.of(ErrorResponse.FieldError.of("purpose", "지원하지 않는 값입니다.")));
		}
	}
}
