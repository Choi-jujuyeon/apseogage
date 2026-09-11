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
import org.springframework.stereotype.Service;

/**
 * PortOne V2 본인인증의 시작과 서버 검증 (AUTH-08 · AUTH-09).
 *
 * <p><b>이 서비스는 계정을 연결하지 않는다.</b> "이 사람이 누구인지"를 확인하고, CI 가 같은
 * 기존 계정이 있으면 알려주기만 한다. 연결은 사용자가 동의를 담아 AUTH-10 을 부를 때만
 * 일어난다 (BR-025 · S15P21A308-428).
 *
 * <p><b>Client 가 보낸 결과를 믿지 않는다</b> (FR-AUTH-007). 상태와 CI 는 PortOne 에게
 * 직접 물어 확인한 값만 쓴다.
 */
@Service
public class IdentityVerificationService {

	private static final Logger log = LoggerFactory.getLogger(IdentityVerificationService.class);

	/** 인증 요청·연결 절차의 유효 시간. 계약이 정한 10분이다 (AUTH-08 §2 · AUTH-09 §2). */
	private static final Duration VALIDITY = Duration.ofMinutes(10);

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
			@Value("${apseogage.portone.ci-pepper:}") String ciPepper) {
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
			// 같은 키의 재요청이다. 새 자원을 만들지 않는다 (공통규약 §9).
			PendingVerificationStore.Pending pending = reused.get();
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

		pendingStore.save(new PendingVerificationStore.Pending(
				identityVerificationId, userId, purpose, expiresAt));
		pendingStore.rememberIdempotencyKey(userId, idempotencyKey, identityVerificationId);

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
	 * @param requestId 추적용. 저장하는 CI 행에 남긴다 (NFR-024)
	 */
	public VerificationOutcome verify(
			long userId, String identityVerificationId, String requestId) {

		requirePendingOf(userId, identityVerificationId);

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

		VerificationOutcome.LinkCandidate candidate = userIdentityService.recordAndFindCandidate(
				userId, ci, identityVerificationId, verifiedAt, requestId);

		return VerificationOutcome.verified(
				identityVerificationId, verifiedAt, candidate, clock.instant().plus(VALIDITY));
	}

	/**
	 * 없는·만료된·<b>남의</b> 식별자를 하나로 합쳐 {@code 404} 다.
	 *
	 * <p>소유자가 다를 때 {@code 403} 을 주면 그 식별자가 존재한다는 것을 알려준다
	 * (공통규약 §2).
	 */
	private void requirePendingOf(long userId, String identityVerificationId) {
		boolean mine = pendingStore.find(identityVerificationId)
				.filter(pending -> pending.userId() == userId)
				.isPresent();
		if (!mine) {
			throw new BusinessException(ErrorCode.VERIFICATION_NOT_FOUND);
		}
	}

	private ProtectedCi protect(String rawCi) {
		try {
			return ProtectedCi.of(rawCi, ciPepper);
		} catch (IllegalStateException notConfigured) {
			// pepper 가 없다. 보호 없이 CI 를 저장하느니 기능을 멈춘다 (NFR-032).
			// 사용자가 할 수 있는 일이 없으므로 소셜 제공자 미설정과 같이 502 다.
			log.error("CI_HASH_SECRET 이 없어 CI 를 저장할 수 없다");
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
