package com.ssafy.apseogage.simulation.optimization.presentation;

import com.ssafy.apseogage.simulation.common.api.PublicId;
import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.error.ErrorCode;
import com.ssafy.apseogage.simulation.optimization.infrastructure.JdbcOptimizationRunRepository;
import com.ssafy.apseogage.simulation.optimization.infrastructure.JdbcOptimizationRunRepository.PersistedCandidate;
import com.ssafy.apseogage.simulation.optimization.infrastructure.JdbcOptimizationRunRepository.PersistedRun;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * OPT-02 내부 API (docs/api-spec/endpoints/opt.md [OPT-02], BE-033 Spec
 * 2026-09-14-be033-auto-placement-candidate-search).
 *
 * <p><b>이 컨트롤러가 채우는 필드는 {@code searchEvidence} 계열(generatedCandidates·
 * evaluatedCandidates·rejectedByConstraint·resultState·feasible)과 후보의 배정(rank·
 * modifiedConditions), 그리고 {@code resultState=INFEASIBLE}일 때의 {@code conflicts}·
 * {@code minimumRelaxations}(BE-034 §구현범위 5)뿐이다.</b> {@code opt.md} 본문이 예시로
 * 보여주는 {@code plans[].changes}·{@code metrics}·{@code selectionReason}·{@code tradeOff}·
 * {@code actions} 같은 Rescue Plan 서술 필드는 {@code optimization_candidate}의
 * {@code perspective}·{@code selection_reason}·{@code score}처럼 <b>이 저장(BE-033)이 채우지
 * 않는 컬럼</b>이라 여기서도 만들지 않는다(BE-035 범위, {@code JdbcOptimizationRunRepository}
 * 클래스 주석 참조). {@code minimumRelaxations}도 마찬가지로 "얼마나 모자란지"만 말하고 "어느
 * 제약을 얼마로 풀면 되는지"는 말하지 않는다 — 그건 제한 재탐색(원래 BE-036) 몫이며 이 계산은
 * 재탐색을 하지 않는다.
 *
 * <p>호출자는 Gateway 뿐이다. 공개 프록시 신설은 이번 범위가 아니다(§CARD-06 컨트롤러와 같은 관례).
 */
@RestController
@Profile("api")
@RequestMapping("/internal/optimizations")
@Tag(name = "Optimization Result (내부)", description = """
		CARD-06 이 202 로 접수한 탐색의 결과 조회 내부 API. N 이 작아 CARD-06 이 200 으로 즉답한 경우는
		호출하지 않는다. 계약 정본: docs/api-spec/endpoints/opt.md [OPT-02]""")
public class OptimizationResultController {

	private final JdbcOptimizationRunRepository runs;

	public OptimizationResultController(DataSource dataSource) {
		this.runs = new JdbcOptimizationRunRepository(dataSource);
	}

	@Operation(summary = "OPT-02 — 탐색 결과 조회", description = """
			유효 후보가 없어도 오류가 아니라 200 으로 반환한다(feasible=false). resultState 는
			CARD-06 200 응답과 같은 enum 이다(OPTIMAL/BEST_IN_REDUCED/BEST_SO_FAR/INFEASIBLE).""")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "조회 성공 (feasible=false 포함)"),
			@ApiResponse(responseCode = "404", description = "OPTIMIZATION_NOT_FOUND — 없거나 타 사업장")
	})
	@GetMapping("/{optimizationId}")
	public Response find(@PathVariable String optimizationId, @RequestParam long businessId) {
		String publicId = PublicId.parse(PublicId.Prefix.OPTIMIZATION_RUN, optimizationId).value();
		PersistedRun run = runs.findByPublicId(businessId, publicId)
				.orElseThrow(() -> new BusinessException(ErrorCode.OPTIMIZATION_NOT_FOUND));
		return Response.of(run);
	}

	/**
	 * CARD-06·OPT-02 공통 {@code searchEvidence} 필드 집합(card.md CARD-06 §2-1과 동일 이름).
	 * {@code plans}는 아직 만들지 않는다 — 순위(rank)·배정만 있고 관점 분류·근거 문장은 BE-035 몫이다.
	 */
	public record Response(
			String optimizationId, String scenarioId, long scenarioVersion, long twinVersion, String resultState,
			boolean feasible, int generatedCandidates, int evaluatedCandidates, int rejectedByConstraint,
			int retryCount, List<CandidateDto> candidates,
			List<JdbcOptimizationRunRepository.Conflict> conflicts,
			List<JdbcOptimizationRunRepository.MinimumRelaxation> minimumRelaxations,
			java.util.Map<String, Object> goalEvaluation,
			String notice) {

		static Response of(PersistedRun run) {
			return new Response(
					run.optimizationId(), run.scenarioId(), run.scenarioVersion(), run.twinVersion(),
					run.resultState(), run.feasible(), run.generatedCandidates(), run.evaluatedCandidates(),
					run.rejectedByConstraint(), 0,
					run.candidates().stream().map(CandidateDto::of).toList(),
					run.conflicts(), run.minimumRelaxations(),
					// 저장해 둔 1등 후보의 월별 목표 평가를 그대로 내린다(V17) — 조회 시점에 다시
					// 계산하지 않으므로 CARD-06 200 응답의 goalEvaluation 과 항상 같은 값이다.
					// 유효 후보가 없었으면 null 이다.
					run.goalEvaluation(),
					"최종 선택과 실행 책임은 사용자에게 있습니다.");
		}
	}

	/** {@code rank}·{@code modifiedConditions}만 있다 — 관점·선정 근거·metrics 는 BE-035 가 채운다. */
	public record CandidateDto(String candidateId, int rank, boolean selected, java.util.Map<String, String> modifiedConditions) {
		static CandidateDto of(PersistedCandidate c) {
			return new CandidateDto(c.candidateId(), c.rankNo(), c.selected(), c.modifiedConditions());
		}
	}
}
