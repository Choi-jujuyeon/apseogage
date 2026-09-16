package com.ssafy.apseogage.simulation.optimization.presentation;

import com.ssafy.apseogage.simulation.engine.domain.GoalEvaluation;
import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.web.InternalContext;
import com.ssafy.apseogage.simulation.engine.domain.OperatingPolicy;
import com.ssafy.apseogage.simulation.optimization.application.OperatingProfileService;
import com.ssafy.apseogage.simulation.optimization.application.OperatingProfileService.AcceptedJob;
import com.ssafy.apseogage.simulation.optimization.application.OperatingProfileService.Command;
import com.ssafy.apseogage.simulation.optimization.application.OperatingProfileService.Outcome;
import com.ssafy.apseogage.simulation.optimization.application.OperatingProfileService.Placement;
import com.ssafy.apseogage.simulation.optimization.application.OperatingProfileService.SearchEvidence;
import com.ssafy.apseogage.simulation.optimization.application.OperatingProfileService.Source;
import com.ssafy.apseogage.simulation.optimization.application.OperatingProfileService.SyncBody;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CARD-06 내부 API (docs/api-spec/endpoints/card.md [CARD-06], BE-033 Spec
 * 2026-09-14-be033-auto-placement-candidate-search).
 *
 * <p>호출자는 Gateway 뿐이다. Gateway 의 공개 프록시 Controller
 * ({@code /api/v1/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/operating-profile})
 * 신설은 이번 범위가 아니다({@code InternalSimulationResultController}·{@code InternalSimulationJobController}
 * 와 같은 기존 관례) — Spec §제외범위 "Gateway 공개 라우팅 신설".
 *
 * <p><b>{@code @Profile("api")}</b> — worker 전용 프로세스가 두 번째 진입점이 되지 않게 한다.
 */
@RestController
@Profile("api")
@RequestMapping("/internal/operating-profiles")
@Tag(name = "Operating Profile (내부)", description = """
		운영 유형 적용·자동 배치 내부 API. 탐색공간 N 이 작으면 동기 200, 크면 202 로 접수한다.
		호출자는 Gateway 뿐이며 사용자 인증·Ownership 은 Gateway 가 이미 검증했다.
		계약 정본: docs/api-spec/endpoints/card.md [CARD-06]""")
public class OperatingProfileController {

	private final OperatingProfileService service;

	public OperatingProfileController(OperatingProfileService service) {
		this.service = service;
	}

	@Operation(summary = "CARD-06 — 운영 유형 적용·자동 배치", description = """
			N(허용 실행 월 기반 탐색공간) 이 N_TARGET 이하면 그 자리에서 전수 탐색해 200 을 반환하고,
			크면 OPTIMIZATION Job 으로 접수해 202+jobId 를 반환한다. AI는 202 경로에서만(AI-003 축소) 관여하며
			숫자 판정은 항상 Backend 가 결정론적으로 한다.""")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "N ≤ N_TARGET — 동기 전수 탐색 결과"),
			@ApiResponse(responseCode = "202", description = "N > N_TARGET — Job 접수, Location 헤더로 JOB-01 상태 조회"),
			@ApiResponse(responseCode = "422", description = "NO_SEARCHABLE_VARIABLE·NO_VALID_PLACEMENT")
	})
	@PostMapping
	public ResponseEntity<Object> evaluate(
			InternalContext context,
			@RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
			@RequestHeader(value = "X-Request-Id", required = false) String requestId,
			@Valid @RequestBody Request request) {
		if (context.businessId() != request.businessId() || !context.matchesStore(request.storeId())) {
			throw BusinessException.notFound();
		}

		Outcome outcome = service.evaluate(new Command(
				request.businessId(), request.storeId(), request.scenarioId(), request.operatingPolicy(),
				request.autoPlace(), request.expectedScenarioVersion(), request.expectedTwinVersion(),
				traceId(idempotencyKey), traceId(requestId), context.userId()));

		if (outcome.isAsync()) {
			AcceptedJob accepted = outcome.accepted();
			ResponseEntity.BodyBuilder builder = ResponseEntity
					.status(accepted.reused() ? HttpStatus.OK : HttpStatus.ACCEPTED);
			if (!accepted.reused()) {
				builder.location(URI.create("/internal/simulation-jobs/" + accepted.jobId()));
			}
			return builder.body(new AcceptedResponse(accepted.jobId(), accepted.type(), accepted.status()));
		}
		return ResponseEntity.ok(SyncResponse.of(outcome.body()));
	}

	/** {@code Idempotency-Key} 는 Track B(202) 접수에만 쓰인다. 없으면 서버가 만든다(계약 §내부 접수와 동형). */
	private static String traceId(String value) {
		return (value == null || value.isBlank()) ? UUID.randomUUID().toString() : value;
	}

	public record Request(
			@Schema(description = "권한 경계", example = "77") @NotNull Long businessId,
			@Schema(description = "분석 단위", example = "42") @NotNull Long storeId,
			@Schema(description = "대상 시나리오 공개 식별자", example = "scn_01JG2M7XKPZ9WY2RTBCDEF") @NotBlank String scenarioId,
			@Schema(description = "운영 유형 정책(KEEP_RESERVE/MAX_REVENUE)") @NotNull OperatingPolicy operatingPolicy,
			@Schema(description = "true 면 위임 카드의 허용 시작 월 안에서 후보 탐색. false 면 현재 배치의 목표만 평가")
					boolean autoPlace,
			@Schema(description = "현재 초안 버전", example = "3") @NotNull @Positive Long expectedScenarioVersion,
			@Schema(description = "비교할 기준 Twin 버전", example = "14") @NotNull @Positive Long expectedTwinVersion) {
	}

	/** 202/200(reused) — Track B 접수 응답 (card.md CARD-06 §2). */
	public record AcceptedResponse(String jobId, String type, String status) {
	}

	/** 200 — Track A 동기 응답 (card.md CARD-06 §2-1). */
	public record SyncResponse(
			String resultKind, OperatingPolicy operatingPolicy, Source source, List<PlacementDto> placements,
			GoalEvaluationDto goalEvaluation, SearchEvidence searchEvidence, long scenarioVersion,
			String optimizationId) {

		static SyncResponse of(SyncBody body) {
			return new SyncResponse(body.resultKind(), body.operatingPolicy(), body.source(),
					body.placements().stream().map(PlacementDto::of).toList(),
					GoalEvaluationDto.of(body.goalEvaluation()), body.searchEvidence(), body.scenarioVersion(),
					body.optimizationId());
		}
	}

	public record PlacementDto(String cardId, List<String> executionMonths, int runDurationMonths, String reason) {
		static PlacementDto of(Placement p) {
			return new PlacementDto(p.cardId(), p.executionMonths().stream().map(YearMonth::toString).toList(),
					p.runDurationMonths(), p.reason());
		}
	}

	/** {@link GoalEvaluation}을 원 단위 정수로 평탄화한다 — {@link Money}를 그대로 JSON 으로 내리지 않는다. */
	public record GoalEvaluationDto(
			List<MonthlyGoalDto> monthly, int shortfallMonthCount, long totalShortfall, Long minimumGoalMargin,
			Long totalRevenue, Long totalOperatingResult, Boolean hardConstraintsSatisfied, String status,
			String riskResolution, List<String> limitations) {

		static GoalEvaluationDto of(GoalEvaluation ge) {
			return new GoalEvaluationDto(
					ge.monthly().stream().map(MonthlyGoalDto::of).toList(),
					ge.shortfallMonthCount(), ge.totalShortfall().won(),
					ge.minimumGoalMargin() == null ? null : ge.minimumGoalMargin().won(),
					ge.totalRevenue(), ge.totalOperatingResult(), ge.hardConstraintsSatisfied(),
					ge.status().name(), ge.riskResolution(), ge.limitations());
		}
	}

	public record MonthlyGoalDto(
			String month, Long baselineRevenue, long storeReserveWish, long targetBalance, long endingBalance,
			long shortfall) {

		static MonthlyGoalDto of(GoalEvaluation.MonthlyGoal g) {
			return new MonthlyGoalDto(g.month().toString(),
					g.baselineRevenue() == null ? null : g.baselineRevenue().won(),
					g.storeReserveWish().won(), g.targetBalance().won(), g.endingBalance().won(),
					g.shortfall().won());
		}
	}
}
