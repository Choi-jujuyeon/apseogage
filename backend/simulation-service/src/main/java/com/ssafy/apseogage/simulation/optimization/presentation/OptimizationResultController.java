package com.ssafy.apseogage.simulation.optimization.presentation;

import com.ssafy.apseogage.simulation.card.domain.CardSnapshot;
import com.ssafy.apseogage.simulation.card.infrastructure.JdbcCardSnapshotRepository;
import com.ssafy.apseogage.simulation.common.api.PublicId;
import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.error.ErrorCode;
import com.ssafy.apseogage.simulation.optimization.domain.PlanChangeLabels;
import com.ssafy.apseogage.simulation.optimization.infrastructure.JdbcOptimizationRunRepository;
import com.ssafy.apseogage.simulation.optimization.infrastructure.JdbcOptimizationRunRepository.PersistedCandidate;
import com.ssafy.apseogage.simulation.optimization.infrastructure.JdbcOptimizationRunRepository.PersistedRun;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * <p>이 컨트롤러가 채우는 필드는 {@code searchEvidence} 계열(generatedCandidates·
 * evaluatedCandidates·rejectedByConstraint·resultState·feasible), 후보의 배정(rank·
 * modifiedConditions), {@code resultState=INFEASIBLE}일 때의 {@code conflicts}·
 * {@code minimumRelaxations}(BE-034 §구현범위 5), 그리고 <b>{@code plans[]}(BE-035, 추천안
 * 최대 2개)</b>다.
 *
 * <p>{@code plans[].tradeOff}·{@code actions}는 <b>탐색 완료 시점에 저장된 값을 그대로
 * 내린다</b>(AI-005, {@code V21}, Spec 2026-09-16-plan-tradeoff-explanation). 여기서 만들지
 * 않는 이유는 {@code goalEvaluation}과 같다 — 조회 응답을 모델에 묶지 않고, 같은 결과에
 * 같은 문장이 나오게 하고, AI 장애가 탐색 결과 조회를 막지 않게 하기 위해서다. 설명이
 * 없으면 {@code null}·빈 배열이며 그것이 정상이다.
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
	private final JdbcCardSnapshotRepository cards;

	public OptimizationResultController(DataSource dataSource) {
		this.runs = new JdbcOptimizationRunRepository(dataSource);
		this.cards = new JdbcCardSnapshotRepository(dataSource);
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
		Map<String, CardSnapshot> cardsById = new LinkedHashMap<>();
		for (CardSnapshot card : cards.findAll(run.scenarioVersionId())) {
			cardsById.put(card.cardId(), card);
		}
		return Response.of(run, cardsById);
	}

	/**
	 * CARD-06·OPT-02 공통 {@code searchEvidence} 필드 집합(card.md CARD-06 §2-1과 동일 이름) +
	 * BE-035 {@code plans[]}.
	 */
	public record Response(
			String optimizationId, String scenarioId, long scenarioVersion, long twinVersion, String resultState,
			boolean feasible, int generatedCandidates, int evaluatedCandidates, int rejectedByConstraint,
			int retryCount, List<CandidateDto> candidates, List<PlanDto> plans,
			List<JdbcOptimizationRunRepository.Conflict> conflicts,
			List<JdbcOptimizationRunRepository.MinimumRelaxation> minimumRelaxations,
			java.util.Map<String, Object> goalEvaluation,
			String notice) {

		static Response of(PersistedRun run, Map<String, CardSnapshot> cardsById) {
			return new Response(
					run.optimizationId(), run.scenarioId(), run.scenarioVersion(), run.twinVersion(),
					run.resultState(), run.feasible(), run.generatedCandidates(), run.evaluatedCandidates(),
					run.rejectedByConstraint(), 0,
					run.candidates().stream().map(CandidateDto::of).toList(),
					PlanDto.of(run.candidates(), cardsById),
					run.conflicts(), run.minimumRelaxations(),
					// 저장해 둔 1등 후보의 월별 목표 평가를 그대로 내린다(V17) — 조회 시점에 다시
					// 계산하지 않으므로 CARD-06 200 응답의 goalEvaluation 과 항상 같은 값이다.
					// 유효 후보가 없었으면 null 이다.
					run.goalEvaluation(),
					"최종 선택과 실행 책임은 사용자에게 있습니다.");
		}
	}

	/** {@code rank}·{@code modifiedConditions}만 있다 — 관점·선정 근거·metrics 는 {@link PlanDto}가 채운다. */
	public record CandidateDto(String candidateId, int rank, boolean selected, java.util.Map<String, String> modifiedConditions) {
		static CandidateDto of(PersistedCandidate c) {
			return new CandidateDto(c.candidateId(), c.rankNo(), c.selected(), c.modifiedConditions());
		}
	}

	/**
	 * OPT-02 {@code plans[]}(BE-035 §구현범위 6). 관점별 {@code selected=true} 후보에서만
	 * 만든다 — 관점당 최대 1개, Run 전체 최대 2개(두 관점이 같은 배치면 1개로 합쳐진다).
	 */
	public record PlanDto(
			String planId, String perspective, boolean duplicateAcrossProfiles, String selectionReason,
			int rank, String title, List<Map<String, Object>> changes, List<Map<String, Object>> kept,
			String simulationResultId, Map<String, Object> metrics,
			String tradeOff, List<String> actions) {

		static List<PlanDto> of(List<PersistedCandidate> candidates, Map<String, CardSnapshot> cardsById) {
			List<PlanDto> plans = new ArrayList<>();
			for (PersistedCandidate c : candidates) {
				if (!c.selected()) {
					continue;
				}
				// 리뷰 H-1′ — 다른 관점의 "1등"과 같을 때만 병합이다. 판정은 rank_no==1 로 잡는다
				// (selected 가 아니다). rank_no 를 안 보고 modifiedConditions 만 비교하면, K=20
				// 안에 같은 배치가 다른 순위로 다시 나타나는 흔한 경우까지 "동일 배치"로
				// 오판정한다(v1.0 H-1, 거짓 양성). 반대로 selected 로 비교하면, 두 관점이 실제로
				// 같은 배치일 때 병합되어 selected=false 로 낮아진 형제 행을 못 찾는다(v2.0 수정,
				// 거짓 음성 — OptimizationJobExecutor.mergeDuplicateAcrossProfiles 참조).
				// rank_no==1 은 병합 여부와 무관하게 그 관점의 1등을 가리키므로 둘 다 막는다.
				boolean duplicateAcrossProfiles = candidates.stream()
						.anyMatch(other -> other.rankNo() == 1 && !other.perspective().equals(c.perspective())
								&& other.modifiedConditions().equals(c.modifiedConditions()));
				String title = "KEEP_RESERVE".equals(c.perspective()) ? "지키기형 추천" : "최고 매출형 추천";
				// tradeOff·actions 는 탐색 완료 시점에 저장된 값이다(AI-005, V21). 여기서 만들지
				// 않는다 — 조회마다 다른 문장이 나오면 감수할 점을 믿을 수 없다.
				plans.add(new PlanDto(
						c.candidateId(), c.perspective(), duplicateAcrossProfiles, c.selectionReason(), c.rankNo(),
						title, buildChanges(c, cardsById), buildKept(c, cardsById),
						c.resultPublicId(), buildMetrics(c), c.tradeOff(), c.actions()));
			}
			return plans;
		}

		/** 자동 배치 카드만 대상이다 — {@code modifiedConditions}가 그 카드들의 배정만 담는다. */
		private static List<Map<String, Object>> buildChanges(
				PersistedCandidate c, Map<String, CardSnapshot> cardsById) {
			List<Map<String, Object>> changes = new ArrayList<>();
			for (Map.Entry<String, String> e : c.modifiedConditions().entrySet()) {
				CardSnapshot card = cardsById.get(e.getKey());
				String title = card != null ? card.title() : e.getKey();
				List<String> from = card == null
						? List.of()
						: card.executionMonths().stream()
								.map(m -> m.month().toString()).distinct().sorted().toList();
				Map<String, Object> change = new LinkedHashMap<>();
				change.put("field", "executionMonths");
				change.put("from", from);
				change.put("to", List.of(e.getValue()));
				change.put("label", PlanChangeLabels.change(title, e.getValue()));
				changes.add(change);
			}
			return changes;
		}

		/** 잠금·직접 선택 카드(자동 배치 대상이 아니었던 카드) — 이 후보에서도 그대로 유지된다(BR-041). */
		private static List<Map<String, Object>> buildKept(
				PersistedCandidate c, Map<String, CardSnapshot> cardsById) {
			List<Map<String, Object>> kept = new ArrayList<>();
			for (CardSnapshot card : cardsById.values()) {
				if (c.modifiedConditions().containsKey(card.cardId())) {
					continue; // 자동 배치 대상 — changes[] 에 이미 있다
				}
				Map<String, Object> item = new LinkedHashMap<>();
				item.put("cardId", card.cardId());
				item.put("label", PlanChangeLabels.kept(card.title(), card.locked()));
				kept.add(item);
			}
			return kept;
		}

		/**
		 * {@code additionalFinanceCost}·{@code scheduleDelayDays}·{@code newDebt}는 카드 전개
		 * 비교(BE-025)의 몫이라 0으로 둔다 — {@code SimulationJobWorker.buildComparisonMetricsJson}
		 * 과 같은 관례(그 계산이 아직 없을 때의 기본값, 지어낸 값이 아니다).
		 */
		private static Map<String, Object> buildMetrics(PersistedCandidate c) {
			Map<String, Object> metrics = new LinkedHashMap<>();
			metrics.put("firstCashGapAt", c.firstCashGapAt() == null ? null : c.firstCashGapAt().toString());
			metrics.put("minimumBalance", c.minimumBalance());
			metrics.put("safetyMargin", c.safetyMargin());
			metrics.put("additionalFinanceCost", 0L);
			metrics.put("scheduleDelayDays", 0);
			metrics.put("newDebt", 0L);
			return metrics;
		}
	}
}
