package com.ssafy.apseogage.simulation.card.presentation;

import com.ssafy.apseogage.simulation.card.application.CardStorageService.Scope;
import com.ssafy.apseogage.simulation.card.application.TimelineApprovalService;
import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.web.InternalContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CARD-07 타임라인 승인 내부 API (BE-032, docs/api-spec/endpoints/card.md [CARD-07]).
 *
 * <p>{@link com.ssafy.apseogage.simulation.run.presentation.InternalSimulationJobController} 와 같은
 * 규약이다 — 호출자는 Gateway 뿐이고, {@code /internal/**} 은 Nginx 가 외부에서 차단하는
 * private-network 전용 경로이며, {@code @Profile("api")} 로 worker 노드가 두 번째 진입점이 되지
 * 않게 한다(NFR-009). 사용자 인증·Ownership 판정은 Gateway 가 이미 끝냈고, 그래도 저장 계층이
 * {@code businessId}·{@code storeId} 를 다시 조건에 넣는다(NFR-007).
 *
 * <p><b>공개 라우팅은 이 작업 범위가 아니다.</b> Gateway 가 {@code PATCH /api/v1/businesses/
 * {businessId}/stores/{storeId}/scenarios/{scenarioId}/timeline} 를 이 경로로 중계하는 설정은
 * 별도 작업이다(Spec §제외 범위).
 */
@RestController
@Profile("api")
@RequestMapping("/internal/scenarios")
@Tag(name = "카드 타임라인 승인 (내부)", description = """
		CARD-07 — 여러 카드의 실행 월·회차 길이와 운영 유형(OperatingPolicy)을 한 트랜잭션으로 승인 저장한다.
		호출자는 Gateway 뿐이며 Nginx 가 외부에서 차단한다.
		계약 정본: docs/api-spec/endpoints/card.md [CARD-07]""")
public class InternalTimelineController {

	private final TimelineApprovalService approval;

	public InternalTimelineController(TimelineApprovalService approval) {
		this.approval = approval;
	}

	@PatchMapping("/{scenarioId}/timeline")
	@Operation(summary = "CARD-07 타임라인 실행 월·운영 유형 승인",
			description = """
					source.twinVersion 이 있으면 현재 확정 Twin 과 대조해 어긋나면 409 다.
					scenarioVersion 이 어긋나도 409 이며 아무것도 저장하지 않는다.
					잠긴 카드의 일정을 옮기려 하면 422 다.""")
	public TimelineApprovalResponse approve(
			@PathVariable String scenarioId,
			InternalContext context,
			@Valid @RequestBody TimelineApprovalRequest request) {

		if (!context.hasStore()) {
			// 매장 범위가 없는 호출은 이 자원을 지목할 수 없다. 존재 여부를 알려주지 않는다.
			throw BusinessException.notFound();
		}
		Scope scope = new Scope(context.userId(), context.businessId(), context.storeId());
		var snapshot = approval.approve(scope, scenarioId,
				request.expectedScenarioVersion(), request.expectedTwinVersion(),
				request.moveCommands(), request.operatingPolicyOrNull());
		return TimelineApprovalResponse.from(snapshot);
	}
}
