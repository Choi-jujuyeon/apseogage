package com.ssafy.apseogage.financial.pattern.presentation;

import com.ssafy.apseogage.financial.common.api.ApiPaths;
import com.ssafy.apseogage.financial.common.api.PageResponse;
import com.ssafy.apseogage.financial.common.error.BusinessException;
import com.ssafy.apseogage.financial.common.error.ErrorCode;
import com.ssafy.apseogage.financial.common.web.InternalContext;
import com.ssafy.apseogage.financial.pattern.application.RecurringCandidateQuery;
import com.ssafy.apseogage.financial.pattern.application.RecurringCandidateView;
import com.ssafy.apseogage.financial.pattern.domain.PatternStatus;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 반복 후보 확인 API (`FIN-I04` — 공개 계약 {@code REC-01} 을 Gateway 가 여기로 라우팅한다).
 *
 * <p><b>{@code /internal} 아래에 두는 이유.</b> 도메인 서비스는 외부 진입점이 아니다. 공개
 * {@code /api/v1/businesses/{businessId}/stores/{storeId}/recurring-candidates} 는 Gateway 가
 * 받아 인증·Ownership 을 판정하고 이 경로로 넘긴다 (공통규약 §13.1). {@code FIN-I03} 이 세운
 * 구조 그대로다.
 *
 * <p>공개 경로에 있는 {@code businessId} 가 여기 없는 것은 의도다 — <b>범위는 헤더가
 * 정본이다</b> ({@code OQ-013}). 경로에 두면 두 출처가 생기고, 둘이 어긋날 때 무엇을 믿을지가
 * 또 하나의 규약이 된다.
 *
 * <p>{@code sort} 쿼리를 받지 않는다. 계약이 <i>"정렬 기준은 클라이언트가 지정하지 않는다 —
 * 서버가 고정 순서로 내린다"</i> 고 정했다 (FR-NORM-013). 보내도 무시된다.
 */
@RestController
@RequestMapping(ApiPaths.INTERNAL + "/stores/{storeId}/recurring-candidates")
public class RecurringCandidateController {

	private final RecurringCandidateQuery query;

	public RecurringCandidateController(RecurringCandidateQuery query) {
		this.query = query;
	}

	/**
	 * 후보 목록 ({@code REC-01}).
	 *
	 * @param status 상태 필터. {@code DETECTED} · {@code CONFIRMED} · {@code MODIFIED} · {@code EXCLUDED}.
	 *               없으면 전체
	 * @throws BusinessException {@code UNAUTHORIZED} — 필수 헤더 누락 (Resolver 판정).
	 *                           {@code RESOURCE_NOT_FOUND} — 경로와 헤더의 매장 불일치.
	 *                           {@code VALIDATION_ERROR} — 모르는 상태값 또는 음수 페이지
	 */
	@GetMapping
	public PageResponse<RecurringCandidateResponse> list(
			@PathVariable long storeId,
			@RequestParam(required = false) String status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "" + RecurringCandidateQuery.DEFAULT_SIZE) int size,
			InternalContext context) {

		// 경로와 헤더가 다르면 404 다. 403 이 아니다 — 자원 존재를 알려주지 않는다.
		if (!context.matchesStore(storeId)) {
			throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
		}

		Page<RecurringCandidateView> found = query.list(
				context.businessId(), storeId, parseStatus(status), page, size);

		return PageResponse.of(
				found.getContent().stream().map(RecurringCandidateResponse::from).toList(),
				found.getNumber(), found.getSize(), found.getTotalElements());
	}

	/**
	 * 상태 필터 파싱. 모르는 값을 {@code IllegalArgumentException} 으로 흘리지 않는다 —
	 * 그러면 {@code 500} 이 나간다. 사용자 입력이므로 {@code 400} 이다.
	 */
	private static PatternStatus parseStatus(String status) {
		if (status == null || status.isBlank()) {
			return null;
		}
		try {
			return PatternStatus.valueOf(status.trim());
		} catch (IllegalArgumentException e) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "후보 상태 필터 값을 확인해 주세요.");
		}
	}
}
