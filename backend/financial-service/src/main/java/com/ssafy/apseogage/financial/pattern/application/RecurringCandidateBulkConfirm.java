package com.ssafy.apseogage.financial.pattern.application;

import com.ssafy.apseogage.financial.common.error.BusinessException;
import com.ssafy.apseogage.financial.common.error.ErrorCode;
import com.ssafy.apseogage.financial.pattern.domain.PatternStatus;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * {@code REC-03} 일괄 확정 유스케이스 (FR-NORM-006, BR-022).
 *
 * <h2>부분 실패는 예외가 아니다</h2>
 * 후보 하나가 이미 처리됐다고 전체를 되돌리지 않는다. 실패를 <b>값으로</b> 기록하고
 * {@code 200} + {@code failures} 로 돌려준다 — 계약이 그렇게 정했다.
 *
 * <h2>재요청은 당시 결과를 준다</h2>
 * 같은 {@code Idempotency-Key} · 같은 내용이면 저장된 후보별 행으로 응답을 조립한다.
 * 현재 상태로 다시 판단하면 안 된다 — 이 호출로 확정된 후보와 이미 확정돼 실패한
 * 후보가 지금은 둘 다 {@code CONFIRMED} 라 구분되지 않는다.
 *
 * <p><b>이 클래스는 트랜잭션을 열지 않는다.</b> 검증하고, 정규화하고,
 * {@link BulkConfirmExecutor} 를 부르고, 경합에서 지면 다시 읽는다. 트랜잭션 경계가
 * 그쪽에 있는 이유는 그 클래스 Javadoc 에 있다.
 */
@Service
public class RecurringCandidateBulkConfirm {

	/** 계약이 허용하는 일괄 상태. {@code MODIFIED} 는 후보마다 분류가 달라 일괄로 할 수 없다. */
	private static final List<PatternStatus> ALLOWED = List.of(
			PatternStatus.CONFIRMED, PatternStatus.EXCLUDED);

	private final BulkConfirmExecutor executor;

	public RecurringCandidateBulkConfirm(BulkConfirmExecutor executor) {
		this.executor = executor;
	}

	/**
	 * 여러 후보를 한 번에 확정하거나 제외한다.
	 *
	 * @param idempotencyKey 필수 헤더. 없으면 중복 실행을 막을 수 없다
	 * @throws BusinessException {@code VALIDATION_ERROR} — 빈 목록, 허용되지 않은 상태,
	 *                           키 누락. {@code IDEMPOTENCY_KEY_REUSED} — 같은 키에 다른 내용
	 */
	public BulkConfirmResult apply(
			long businessId, long storeId, String idempotencyKey,
			PatternStatus decision, List<String> candidateIds) {

		if (candidateIds == null || candidateIds.isEmpty()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "확정할 후보를 선택해 주세요.");
		}
		if (decision == null || !ALLOWED.contains(decision)) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR,
					"일괄 처리는 확정 또는 제외만 가능합니다.");
		}
		if (idempotencyKey == null || idempotencyKey.isBlank()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Idempotency-Key 가 필요합니다.");
		}

		// 중복을 없애고 정렬한다. 해시가 순서에 흔들리지 않고, 후보 잠금 순서가 고정돼
		// 겹치는 두 배치가 서로를 기다리는 교착이 생기지 않는다.
		List<String> ordered = candidateIds.stream()
				.filter(id -> id != null && !id.isBlank())
				.map(String::trim)
				.distinct()
				.sorted()
				.toList();
		if (ordered.isEmpty()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "확정할 후보를 선택해 주세요.");
		}
		String hash = hashOf(ordered, decision);

		try {
			return executor.execute(businessId, storeId, idempotencyKey.trim(), hash, decision, ordered);
		} catch (DataIntegrityViolationException e) {
			// 같은 키의 동시 요청에서 졌다. 이긴 쪽이 이미 처리했으므로 그 결과를 준다 —
			// 여기서 500 을 내면 멱등성 키를 둔 이유가 없어진다.
			return executor.replay(businessId, storeId, idempotencyKey.trim(), hash)
					.orElseThrow(() -> e);
		}
	}

	/**
	 * 요청 내용의 해시.
	 *
	 * <p>같은 후보 집합에 같은 결정이면 <b>순서가 달라도 같은 요청</b>이다 — 목록을
	 * 정렬한 뒤 해시한다. 줄바꿈으로 나누는 이유는 {@code ["ab","c"]} 와
	 * {@code ["a","bc"]} 가 같은 문자열이 되지 않게 하기 위해서다 (공개 식별자에
	 * 줄바꿈은 들어갈 수 없다).
	 *
	 * <p>SHA-256 hex 는 64자로 {@code request_hash VARCHAR(64)} 와 정확히 맞는다.
	 */
	static String hashOf(List<String> sortedCandidateIds, PatternStatus decision) {
		String canonical = decision.name() + "\n" + String.join("\n", sortedCandidateIds);
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
					.digest(canonical.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException e) {
			// SHA-256 은 모든 JVM 이 제공한다 (JCA 표준). 여기 오면 런타임이 깨진 것이다.
			throw new IllegalStateException("SHA-256 을 쓸 수 없다", e);
		}
	}
}
