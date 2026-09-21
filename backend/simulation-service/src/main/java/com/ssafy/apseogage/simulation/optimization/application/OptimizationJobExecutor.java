package com.ssafy.apseogage.simulation.optimization.application;

import com.ssafy.apseogage.simulation.card.domain.CardEffectSnapshot;
import com.ssafy.apseogage.simulation.card.domain.CardSnapshot;
import com.ssafy.apseogage.simulation.optimization.domain.PlacementSchedule;
import com.ssafy.apseogage.simulation.engine.domain.CashflowEntry;
import com.ssafy.apseogage.simulation.engine.domain.CauseAttribution;
import com.ssafy.apseogage.simulation.engine.domain.GoalEvaluation;
import com.ssafy.apseogage.simulation.engine.domain.Money;
import com.ssafy.apseogage.simulation.engine.domain.MonthlyGoals;
import com.ssafy.apseogage.simulation.engine.domain.MonthlyProjection;
import com.ssafy.apseogage.simulation.engine.domain.MonthlyProjectionInput;
import com.ssafy.apseogage.simulation.engine.domain.OperatingPolicy;
import com.ssafy.apseogage.simulation.engine.domain.SimulationEngine;
import com.ssafy.apseogage.simulation.optimization.domain.AutoPlacementSearch;
import com.ssafy.apseogage.simulation.optimization.domain.CandidateEvaluator;
import com.ssafy.apseogage.simulation.optimization.domain.CandidateEvaluator.ResolvedCard;
import com.ssafy.apseogage.simulation.optimization.domain.CardEffectExpander;
import com.ssafy.apseogage.simulation.optimization.domain.CardMonthScore;
import com.ssafy.apseogage.simulation.optimization.domain.CardMonthScorer;
import com.ssafy.apseogage.simulation.optimization.domain.LexicographicRanking.KeepReserveCandidate;
import com.ssafy.apseogage.simulation.optimization.domain.LexicographicRanking.MaxRevenueCandidate;
import com.ssafy.apseogage.simulation.optimization.domain.LexicographicRanking.PlacementAssignment;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 저장된 카드({@link CardSnapshot})를 {@link AutoPlacementSearch}가 받는 입력으로 조립하고
 * 실행한다(BE-033 Spec §구현범위 1). Worker(Track B)와 CARD-06 동기 경로(Track A) 양쪽이
 * 이 클래스를 쓴다 — "무엇을 준비하느냐"는 같고 "언제 부르느냐"만 다르기 때문이다.
 *
 * <p>카드를 잠금·{@code USER_SELECTED} 대 {@code AUTO_PLACED}로 나눈다(BR-041). 후자는
 * 허용월마다 {@link CardMonthScorer}로 단독 점수를 매겨 {@link RankSumEnumerator}가 쓸 순서를
 * 만든다(Spec §구현범위 2) — 이 순서 자체가 후보를 제거하지 않는다는 원칙은
 * {@code CardMonthScorer}의 문서를 그대로 따른다.
 */
public final class OptimizationJobExecutor {

	private static final Logger log = LoggerFactory.getLogger(OptimizationJobExecutor.class);

	private OptimizationJobExecutor() {
	}

	/** 탐색 변수가 하나도 없다 — 모든 카드가 잠겨 있다(422 {@code NO_SEARCHABLE_VARIABLE}, FR-OPT-001). */
	public static final class NoSearchableVariableException extends RuntimeException {
		public NoSearchableVariableException() {
			super("모든 카드가 잠겨 있거나 실행 월 정보가 없어 탐색 변수가 없다");
		}
	}

	/**
	 * @param cards 이 ScenarioVersion에 속한 카드 전체
	 * @param baselineInput 카드 효과가 없는 순수 Twin 12개월 입력
	 * @param policy 운영 유형 정책
	 * @param baselineRevenue 목표선·매출 나비효과의 분모. 없으면 {@code null}
	 * @param baselineOperatingExpense 지출 나비효과의 분모. 없으면 {@code null}
	 * @param tolerance 1단계 순위 기준의 허용오차
	 * @param deadline 이 시각을 넘기면 탐색을 멈추고 {@code BEST_SO_FAR}로 끝낸다
	 * @param clock 예산 확인에 쓰는 시계. 테스트에서는 고정 시계를 주입한다
	 * @throws NoSearchableVariableException 자동 배치 대상 카드가 하나도 없을 때
	 */
	public static AutoPlacementSearch.Result run(
			List<CardSnapshot> cards,
			MonthlyProjectionInput baselineInput,
			OperatingPolicy policy,
			List<Money> baselineRevenue,
			Map<YearMonth, Money> baselineOperatingExpense,
			BigDecimal tolerance,
			Instant deadline,
			Clock clock) {
		return runInternal(cards, baselineInput, policy, baselineRevenue, baselineOperatingExpense, tolerance,
				deadline, clock, null, 0, 0, null, null).result();
	}

	/**
	 * @param result Track A와 같은 {@link AutoPlacementSearch.Result}
	 * @param reductionRounds AI-003이 실제로 줄인 라운드 수. {@code reducer==null}이거나
	 *     {@code N<=nTarget}이거나 축소가 재검증에 실패했으면(fail-closed) 0이다
	 */
	public record ExecutionResult(AutoPlacementSearch.Result result, int reductionRounds) {
	}

	/**
	 * {@link #run}과 같지만 AI-003 Track B 축소를 끼워 넣는다(Spec
	 * 2026-09-14-ai003-track-b-search-reduction §구현범위 10). {@code Worker}의 비동기(202)
	 * 경로만 쓴다 — Track A(동기 200)는 {@code N<=nTarget}이 보장돼 있어 호출할 이유가 없다.
	 *
	 * @param reducer {@code null}이면 축소를 시도하지 않는다({@code apseogage.ai.base-url}
	 *     미설정 — FR-AI-013)
	 * @param nTarget 이 값보다 커야 축소를 시도한다. Backend가 정한다(제1원칙)
	 * @param nFloor 다양성 하한. {@code reducer}에게 그대로 전달한다
	 * @param cancelled 사용자가 취소를 눌렀는지. 후보마다 확인하므로 <b>호출자가 비용을 통제해야
	 *     한다</b>(DB 조회라면 주기를 제한할 것). {@code null}이면 취소를 확인하지 않는다.
	 *     취소가 잡히면 예산 소진과 같은 경로로 탐색을 끊는다 — 부분 결과는 호출자가
	 *     {@code searchComplete=false}로 보고 폐기한다(FR-JOB-008)
	 * @param progressListener 축소 구간의 <b>단계 경계와 라운드 진행</b>을 알린다(AI-012).
	 *     호출자(Worker)가 {@code JOB-01}의 {@code phase}를 채우는 데 쓴다.
	 *     축소를 타면 {@code onReductionStarted} → {@code onRoundCompleted}* →
	 *     {@code onSearchStarted} 순서로, <b>축소를 건너뛰거나 리듀서가 없어도
	 *     {@code onSearchStarted}는 반드시 온다</b> — 그래야 단계가 준비 상태에 멈추지 않는다.
	 *     {@code null}이면 아무 알림도 받지 않는다
	 *     ({@link SearchSpaceReducer.RoundProgressListener#NO_OP}와 동치)
	 */
	public static ExecutionResult runWithReduction(
			List<CardSnapshot> cards,
			MonthlyProjectionInput baselineInput,
			OperatingPolicy policy,
			List<Money> baselineRevenue,
			Map<YearMonth, Money> baselineOperatingExpense,
			BigDecimal tolerance,
			Instant deadline,
			Clock clock,
			SearchSpaceReducer reducer,
			long nTarget,
			long nFloor,
			BooleanSupplier cancelled,
			SearchSpaceReducer.RoundProgressListener progressListener) {
		return runInternal(cards, baselineInput, policy, baselineRevenue, baselineOperatingExpense, tolerance,
				deadline, clock, reducer, nTarget, nFloor, cancelled, progressListener);
	}

	/**
	 * 이긴 후보 하나를 실제로 전개·계산해 <b>월별 12칸이 들어 있는</b> {@link GoalEvaluation}을
	 * 만든다(BE-033, 2026-09-14 사용자 결정 ⓐ).
	 *
	 * <p><b>두 경로가 같이 쓴다.</b> 동기(Track A)는 응답에 바로 싣고, 비동기(Track B)는 저장해
	 * OPT-02가 꺼내 쓴다 — 그래야 두 응답의 {@code goalEvaluation}이 같은 계산에서 나온다.
	 *
	 * <p>{@link CandidateEvaluator}·{@link CardMonthScorer}는 순위용 <b>요약값</b>만 돌려주므로
	 * 여기서 같은 전개·엔진 호출을 한 번 더 한다 — 월별 행 자체를 반환하는 기존 메서드가 없다.
	 * 탐색이 끝난 뒤 1회뿐이라 비용은 후보 1개 평가와 같다.
	 *
	 * @param winningAssignments 1등 후보의 {@code AUTO_PLACED} 배정. 비어 있으면 {@code null} 반환
	 * @return 유효 후보가 없으면 {@code null}. {@code baselineRevenue}가 없으면(OQ-031)
	 *     {@code status=NOT_EVALUABLE} + 빈 {@code monthly[]} — 0원으로 채우지 않는다(BR-007)
	 */
	public static GoalEvaluation evaluateWinner(
			List<CardSnapshot> cards,
			List<PlacementAssignment> winningAssignments,
			MonthlyProjectionInput baselineInput,
			OperatingPolicy policy,
			List<Money> baselineRevenue,
			Map<YearMonth, Money> baselineOperatingExpense) {
		if (winningAssignments == null || winningAssignments.isEmpty()) {
			return null;
		}
		return evaluatePlacement(resolvePlacedCards(cards, winningAssignments), baselineInput, policy,
				baselineRevenue, baselineOperatingExpense);
	}

	/**
	 * 실행 월이 이미 확정된 카드 묶음 하나를 계산해 {@link GoalEvaluation}을 만든다.
	 *
	 * <p>{@link #evaluateWinner}가 탐색 결과에 쓰고, {@code autoPlace=false}(탐색 없이 현재 배치만
	 * 평가) 경로가 저장된 실행 월에 그대로 쓴다 — 두 경우의 계산이 갈라지지 않게 한 곳에 둔다.
	 *
	 * <p><b>실패해도 {@code null}일 뿐 예외를 밖으로 내보내지 않는다.</b> 이 표는 부가 정보이고
	 * 본질은 탐색 결과다 — 엔진이 여기서 던진다고 60초짜리 탐색을 통째로 버리거나 동기 요청을
	 * {@code 500}으로 끝내지 않는다. 대신 반드시 로그를 남긴다: 조용히 {@code null}을 돌려주면
	 * 진짜 버그가 "원래 표가 없는 경우"로 묻힌다.
	 */
	public static GoalEvaluation evaluatePlacement(
			List<ResolvedCard> placedCards,
			MonthlyProjectionInput baselineInput,
			OperatingPolicy policy,
			List<Money> baselineRevenue,
			Map<YearMonth, Money> baselineOperatingExpense) {
		try {
			return computePlacement(placedCards, baselineInput, policy, baselineRevenue,
					baselineOperatingExpense).goalEvaluation();
		} catch (RuntimeException e) {
			log.warn("월별 목표 평가를 만들지 못했다 — 표 없이 결과만 남긴다. class={} message={}",
					e.getClass().getSimpleName(), e.getMessage());
			return null;
		}
	}

	/**
	 * 한 배치의 계산 결과 — 월별 12칸 원장과 그 위에서 만든 목표 평가.
	 *
	 * <p>{@code goalEvaluation} 은 운영 정책이 없으면 {@code null} 이다 ({@code BASELINE}).
	 * {@code projection} 은 항상 있다.
	 *
	 * @param planInput {@code projection} 을 만든 입력 그대로. Twin 흐름과 모든 카드 전개분이
	 *     합쳐져 있다 — {@code CauseAttribution.compute} 가 leave-one-out 역산의 원본으로
	 *     요구하는 값이라 밖으로 돌려준다 (BE-025-1, Spec 2026-09-15 §구현범위 4)
	 * @param cardGroups 카드별로 나뉜 전개 결과. 합쳐지기 전 상태라 어느 흐름이 어느 카드에서
	 *     나왔는지 알 수 있다. 카드가 없으면 빈 리스트다
	 * @param unresolvedEffectIds 전개하지 못한 효과들. 분모 부재(OQ-031)·겹침·기간 초과 등이며
	 *     계산에서 빠졌다. 0원으로 대체하지 않았다는 사실을 호출자가 사용자에게 알릴 수 있게
	 *     돌려준다 (BR-007, FR-TWIN-008)
	 */
	public record PlacementEvaluation(MonthlyProjection projection, GoalEvaluation goalEvaluation,
			MonthlyProjectionInput planInput, List<CauseAttribution.CardGroup> cardGroups,
			List<String> unresolvedEffectIds) {

		public PlacementEvaluation {
			cardGroups = List.copyOf(cardGroups);
			unresolvedEffectIds = List.copyOf(unresolvedEffectIds);
		}
	}

	/**
	 * {@link #evaluatePlacement} 와 같은 계산이되 <b>월별 원장까지 돌려주고 실패를 삼키지 않는다</b>
	 * (BE-044, Spec 2026-09-14-be044-editor-preview-and-result-kind §구현범위 1).
	 *
	 * <p>CARD-08 미리보기는 12개월 {@code endingBalance} 자체가 응답의 본문이라 계산에 실패하면
	 * 돌려줄 것이 없다 — {@code null} 로 삼키면 "표가 원래 없는 경우"와 구분되지 않으므로
	 * 호출자가 {@code 503 ENGINE_UNAVAILABLE} 로 옮길 수 있게 예외를 그대로 올린다.
	 * 최적화 경로(부가 정보)는 기존대로 {@link #evaluatePlacement} 가 삼킨다.
	 */
	public static PlacementEvaluation computePlacement(
			List<ResolvedCard> placedCards,
			MonthlyProjectionInput baselineInput,
			OperatingPolicy policy,
			List<Money> baselineRevenue,
			Map<YearMonth, Money> baselineOperatingExpense) {
		YearMonth latestCoveredMonth = baselineInput.baseMonth().plusMonths(11);
		Map<YearMonth, Money> baselineRevenueByMonth =
				CandidateEvaluator.toMonthMap(baselineInput.baseMonth(), baselineRevenue);

		List<CashflowEntry> allEntries = new ArrayList<>(baselineInput.entries());
		// 카드별로 나눠 담아 둔다 — 합치고 나면 어느 흐름이 어느 카드에서 나왔는지 복원할 수 없고,
		// 원인 기여도(CauseAttribution)가 그 구분을 요구한다 (BE-025-1 §구현범위 4).
		List<CauseAttribution.CardGroup> cardGroups = new ArrayList<>(placedCards.size());
		List<String> unresolvedEffectIds = new ArrayList<>();
		for (ResolvedCard card : placedCards) {
			CardEffectExpander.Result expansion = CardEffectExpander.expand(
					card.effects(), card.executionMonths(), latestCoveredMonth,
					baselineRevenueByMonth, baselineOperatingExpense);
			// 전개하지 못한 효과는 빼고 계산한다 — 0원으로 대체하지 않는다(BR-007).
			allEntries.addAll(expansion.entries());
			// 전개된 흐름이 하나도 없으면 그룹 자체를 만들지 않는다 (BE-025-1 REVIEW MEDIUM-1).
			// 넣어 두면 leave-one-out 이 "뺄 것이 없는" 카드에 대해 impactAmount=0 을 계산해
			// cause_contributions 에 저장한다 — "모른다"(unresolvedEffectIds 로 이미 밝힌 사실)를
			// "영향이 0원으로 확정됐다"로 바꿔 말하는 것과 같다 (BR-007·FR-TWIN-008 위반,
			// data_basis_limitations 가 같은 카드를 "기준값이 없어 반영 못함"이라 적는 것과 모순).
			if (!expansion.entries().isEmpty()) {
				cardGroups.add(new CauseAttribution.CardGroup(
						card.cardId(), card.title() == null ? card.cardId() : card.title(), expansion.entries()));
			}
			unresolvedEffectIds.addAll(expansion.unresolvedEffectIds());
		}

		// 정책이 없으면(BASELINE) 목표도 없다 — SimulationJobWorker 의 SIMULATION 경로와 같은
		// 규칙이다. CARD-06 은 정책이 항상 있지만 CARD-08 미리보기는 운영 유형을 아직 안 고른
		// 편집 중에도 잔액 12칸을 그려야 한다(BE-044).
		MonthlyGoals goals = policy == null
				? null : MonthlyGoals.of(policy, baselineRevenue, baselineInput.minimumReserve());
		MonthlyProjectionInput trial = new MonthlyProjectionInput(
				baselineInput.storeId(), baselineInput.twinVersion(), baselineInput.baseDate(),
				baselineInput.balanceAsOf(), baselineInput.openingBalance(), baselineInput.monthStartBalance(),
				baselineInput.actualCashIn(), baselineInput.actualCashOut(), baselineInput.minimumReserve(),
				goals == null ? null : goals.targetBalance(), baselineInput.coverageThrough(),
				baselineInput.confidenceLevel(), baselineInput.limitations(), allEntries);

		MonthlyProjection projection = new SimulationEngine().runMonthly(trial);
		return new PlacementEvaluation(projection,
				GoalEvaluation.evaluate(policy, goals, projection, projection.risk()),
				trial, cardGroups, unresolvedEffectIds);
	}

	/**
	 * 저장된 카드 목록을 실행 월이 확정된 {@link ResolvedCard} 목록으로 바꾼다 —
	 * 잠금/{@code USER_SELECTED} vs {@code AUTO_PLACED} 판정은 {@link #runInternal}과 같다(BR-041).
	 *
	 * <p><b>탐색이 월을 배정하는 최적화 경로 전용이다.</b> {@code AUTO_PLACED}면서 잠기지 않은
	 * 카드는 {@code winningAssignments}에 배정이 없으면 빠진다 — 저장된 {@code executionMonths}를
	 * 보지 않는다. 탐색 결과를 반영하는 것이 목적이기 때문이다.
	 *
	 * <p><b>탐색이 없는 경로에서 빈 목록을 넘겨 쓰면 안 된다</b> (BE-025-1 REVIEW HIGH-1) —
	 * 접수 검증이 이미 실행 월을 확정해 둔 {@code AUTO_PLACED} 카드를 통째로 잃는다.
	 * {@code SimulationJobWorker}의 SIMULATION 경로와 {@code ScenarioPreviewService}는 각자
	 * "enabled + 확정 executionMonths" 규칙을 쓴다.
	 */
	private static List<ResolvedCard> resolvePlacedCards(
			List<CardSnapshot> cards, List<PlacementAssignment> winningAssignments) {
		Map<String, YearMonth> byCard = new LinkedHashMap<>();
		for (PlacementAssignment a : winningAssignments) {
			byCard.put(a.cardId(), a.month());
		}
		List<ResolvedCard> resolved = new ArrayList<>();
		for (CardSnapshot card : cards) {
			if (!card.eligibleForOptimization()) {
				continue;
			}
			boolean autoPlaced = "AUTO_PLACED".equals(card.scheduleMode()) && !card.locked();
			if (autoPlaced) {
				YearMonth month = byCard.get(card.cardId());
				if (month != null) {
					resolved.add(new ResolvedCard(card.cardId(), card.title(), card.effects(), PlacementSchedule.at(card, month)));
				}
				continue;
			}
			List<YearMonth> months = card.executionMonths().stream()
					.map(CardSnapshot.ExecutionMonth::month).distinct().sorted().toList();
			if (!months.isEmpty()) {
				resolved.add(new ResolvedCard(card.cardId(), card.title(), card.effects(), months));
			}
		}
		return resolved;
	}

	// ── BE-035 §구현범위 1~4 — 추천안 선정·유사 후보 표시·선정 근거 ─────────────────
	//
	// 새 클래스를 만들지 않는다(ponytail 6단 사다리 — 이 조립은 AutoPlacementSearch 결과와
	// evaluateWinner 만 있으면 되는 이 클래스의 연장선이라 5단: 기존 파일 확장으로 충분하다).
	// JdbcOptimizationRunRepository 는 순수 영속화만 하고 Engine 호출을 모른다(그 클래스
	// Javadoc대로) — 그래서 이 조립은 여기, application 계층에 둔다.

	/** SIM-02 상위 10개가 담을 개선안 수(FR-SIM-023, 2026-09-14 사용자 결정). */
	private static final int IMPROVEMENT_SUGGESTION_LIMIT = 10;

	/**
	 * 두 관점 순위에서 추천안·유사 후보·선정 근거를 조립한다(§구현범위 2·3·4). 반환 순서는
	 * KEEP_RESERVE 전체 → MAX_REVENUE 전체이며, 호출자(저장소)가 각 관점 안에서의 순서를
	 * {@code rankNo}로 다시 보장할 필요는 없다 — 이미 순위 오름차순이다.
	 *
	 * <p>결과는 {@link AutoPlacementSearch.PersistableCandidate}(domain)로 돌려준다 — 저장소
	 * ({@code JdbcOptimizationRunRepository}, infrastructure)가 이 application 클래스가 아니라
	 * domain 레코드에만 의존하게 하기 위해서다(기존 계층 방향 유지).
	 *
	 * @param cards 이 ScenarioVersion 의 카드 전체 — {@link #evaluateWinner} 재계산에 필요하다
	 * @param result {@link AutoPlacementSearch}의 두 관점 순위(저장 상한 K 로 아직 자르지 않은 전체)
	 * @param policy 이 Job 이 실행된 운영 유형 — "Job 소유 관점"(개선안 10개의 출처)을 정한다
	 */
	public static List<AutoPlacementSearch.PersistableCandidate> selectForPersistence(
			List<CardSnapshot> cards,
			AutoPlacementSearch.Result result,
			MonthlyProjectionInput baselineInput,
			OperatingPolicy policy,
			List<Money> baselineRevenue,
			Map<YearMonth, Money> baselineOperatingExpense) {
		List<AutoPlacementSearch.PersistableCandidate> keepReserveRows = buildKeepReserveRows(result.rankedCandidates());
		List<AutoPlacementSearch.PersistableCandidate> maxRevenueRows = buildMaxRevenueRows(result.rankedMaxRevenueCandidates());
		mergeDuplicateAcrossProfiles(keepReserveRows, maxRevenueRows);

		boolean ownIsKeepReserve = policy.profileType() == OperatingPolicy.ProfileType.KEEP_RESERVE;
		List<AutoPlacementSearch.PersistableCandidate> ownRows = ownIsKeepReserve ? keepReserveRows : maxRevenueRows;

		Set<String> needsEvaluation = new LinkedHashSet<>();
		if (!keepReserveRows.isEmpty()) {
			needsEvaluation.add(keepReserveRows.get(0).candidateId());
		}
		if (!maxRevenueRows.isEmpty()) {
			needsEvaluation.add(maxRevenueRows.get(0).candidateId());
		}
		ownRows.stream()
				.filter(row -> !row.isDuplicate())
				.limit(IMPROVEMENT_SUGGESTION_LIMIT)
				.forEach(row -> needsEvaluation.add(row.candidateId()));

		Map<String, GoalEvaluation> evaluated = new HashMap<>();
		for (AutoPlacementSearch.PersistableCandidate row : concat(keepReserveRows, maxRevenueRows)) {
			if (!needsEvaluation.contains(row.candidateId()) || evaluated.containsKey(row.candidateId())) {
				continue;
			}
			evaluated.put(row.candidateId(), evaluateWinner(
					cards, row.assignments(), baselineInput, policy, baselineRevenue, baselineOperatingExpense));
		}

		return concat(keepReserveRows, maxRevenueRows).stream()
				.map(row -> row.withGoalEvaluation(evaluated.get(row.candidateId())))
				.toList();
	}

	private static List<AutoPlacementSearch.PersistableCandidate> buildKeepReserveRows(List<KeepReserveCandidate> ranked) {
		List<AutoPlacementSearch.PersistableCandidate> rows = new ArrayList<>();
		Object lastTuple = null;
		for (int i = 0; i < ranked.size(); i++) {
			KeepReserveCandidate c = ranked.get(i);
			int rankNo = i + 1;
			List<Object> tuple = List.of(c.shortfallTotal(), c.shortfallMonthCount(), c.minimumCashBuffer());
			boolean isDuplicate = i > 0 && tuple.equals(lastTuple);
			lastTuple = tuple;
			boolean selected = rankNo == 1;
			String reason = isDuplicate
					? "상위 후보와 지표가 같아 중복"
					: String.format("%s현금 부족 없이 월말 목표 미달이 가장 작음 (미달 %d개월, 합계 %d원)",
							selected ? "" : rankNo + "순위 대안 — ", c.shortfallMonthCount(), c.shortfallTotal().won());
			rows.add(new AutoPlacementSearch.PersistableCandidate(
					c.candidateId(), "KEEP_RESERVE", rankNo, isDuplicate, selected, false, reason,
					c.assignments(), null));
		}
		return rows;
	}

	private static List<AutoPlacementSearch.PersistableCandidate> buildMaxRevenueRows(List<MaxRevenueCandidate> ranked) {
		List<AutoPlacementSearch.PersistableCandidate> rows = new ArrayList<>();
		Object lastTuple = null;
		for (int i = 0; i < ranked.size(); i++) {
			MaxRevenueCandidate c = ranked.get(i);
			int rankNo = i + 1;
			List<Object> tuple = List.of(c.plannedRevenueTotal(), c.operatingResult(), c.minimumCashBuffer());
			boolean isDuplicate = i > 0 && tuple.equals(lastTuple);
			lastTuple = tuple;
			boolean selected = rankNo == 1;
			String reason = isDuplicate
					? "상위 후보와 지표가 같아 중복"
					: String.format("%s현금 부족 없이 12개월 계획 매출이 가장 큼 (%d원)",
							selected ? "" : rankNo + "순위 대안 — ", c.plannedRevenueTotal().won());
			rows.add(new AutoPlacementSearch.PersistableCandidate(
					c.candidateId(), "MAX_REVENUE", rankNo, isDuplicate, selected, false, reason,
					c.assignments(), null));
		}
		return rows;
	}

	/**
	 * 두 관점의 1등이 같은 배치({@code candidateId} 동일)면 KEEP_RESERVE 만 추천안으로 남기고
	 * MAX_REVENUE 쪽은 제외한다(§구현범위 2, FR-OPT-008). {@code candidateId}는 (카드→월) 배정을
	 * 오름차순 정렬해 만든 문자열이라(AutoPlacementSearch#assignmentKey) 두 리스트가 같은 값을
	 * 가지면 실제로 같은 배치다.
	 */
	private static void mergeDuplicateAcrossProfiles(
			List<AutoPlacementSearch.PersistableCandidate> keepReserveRows, List<AutoPlacementSearch.PersistableCandidate> maxRevenueRows) {
		if (keepReserveRows.isEmpty() || maxRevenueRows.isEmpty()) {
			return;
		}
		AutoPlacementSearch.PersistableCandidate keepTop = keepReserveRows.get(0);
		AutoPlacementSearch.PersistableCandidate revenueTop = maxRevenueRows.get(0);
		if (!keepTop.candidateId().equals(revenueTop.candidateId())) {
			return;
		}
		keepReserveRows.set(0, new AutoPlacementSearch.PersistableCandidate(keepTop.candidateId(), keepTop.perspective(),
				keepTop.rankNo(), false, true, true, keepTop.selectionReason(), keepTop.assignments(), null));
		maxRevenueRows.set(0, new AutoPlacementSearch.PersistableCandidate(revenueTop.candidateId(), revenueTop.perspective(),
				revenueTop.rankNo(), true, false, true, "두 운영 유형의 1등이 같은 배치", revenueTop.assignments(), null));
	}

	private static List<AutoPlacementSearch.PersistableCandidate> concat(List<AutoPlacementSearch.PersistableCandidate> a, List<AutoPlacementSearch.PersistableCandidate> b) {
		return Stream.concat(a.stream(), b.stream()).toList();
	}

	private static ExecutionResult runInternal(
			List<CardSnapshot> cards,
			MonthlyProjectionInput baselineInput,
			OperatingPolicy policy,
			List<Money> baselineRevenue,
			Map<YearMonth, Money> baselineOperatingExpense,
			BigDecimal tolerance,
			Instant deadline,
			Clock clock,
			SearchSpaceReducer reducer,
			long nTarget,
			long nFloor,
			BooleanSupplier cancelled,
			SearchSpaceReducer.RoundProgressListener progressListener) {
		Objects.requireNonNull(cards, "cards");
		Objects.requireNonNull(baselineInput, "baselineInput");

		YearMonth latestCoveredMonth = baselineInput.baseMonth().plusMonths(11);
		Money storeReserveWish = baselineInput.minimumReserve();
		Map<YearMonth, Money> baselineRevenueByMonth =
				CandidateEvaluator.toMonthMap(baselineInput.baseMonth(), baselineRevenue);

		List<ResolvedCard> fixedCards = new ArrayList<>();
		Map<String, List<YearMonth>> rankedMonthsByCard = new LinkedHashMap<>();
		Map<String, List<CardEffectSnapshot>> effectsByCard = new LinkedHashMap<>();
		Map<String, Map<YearMonth, CardMonthScore>> scoresByCard = new LinkedHashMap<>();

		for (CardSnapshot card : cards) {
			if (!card.eligibleForOptimization()) {
				continue;
			}
			boolean autoPlaced = "AUTO_PLACED".equals(card.scheduleMode()) && !card.locked();
			if (!autoPlaced) {
				List<YearMonth> months = card.executionMonths().stream()
						.map(CardSnapshot.ExecutionMonth::month)
						.distinct()
						.sorted()
						.toList();
				if (months.isEmpty()) {
					continue; // 실행월 정보가 없는 카드는 참여시킬 수 없다 — 데이터 불완전, 방어적으로 제외
				}
				fixedCards.add(new ResolvedCard(card.cardId(), card.title(), card.effects(), months));
				continue;
			}

			List<YearMonth> allowed = card.allowedMonths().stream()
					.map(CardSnapshot.AllowedMonth::month)
					.distinct()
					.sorted()
					.toList();
			if (allowed.isEmpty()) {
				continue; // AUTO_PLACED 인데 허용월이 없다 — 이 카드는 탐색 변수에서 제외한다
			}
			allowed = allowed.stream().filter(month -> PlacementSchedule.allowed(card, month))
					.filter(month -> PlacementSchedule.at(card, month).stream().allMatch(start ->
							!start.isBefore(baselineInput.baseMonth()) && !start.plusMonths(
									(card.runDurationMonths() == null ? 1 : card.runDurationMonths()) - 1L).isAfter(latestCoveredMonth)))
					.toList();
			RankedCard ranked = rankMonths(card, allowed, baselineInput, latestCoveredMonth,
					policy, baselineRevenueByMonth, baselineRevenue, baselineOperatingExpense, storeReserveWish);
			rankedMonthsByCard.put(card.cardId(), ranked.months());
			effectsByCard.put(card.cardId(), card.effects());
			scoresByCard.put(card.cardId(), ranked.scores());
		}

		if (rankedMonthsByCard.isEmpty()) {
			throw new NoSearchableVariableException();
		}

		Map<String, List<YearMonth>> effectiveMonthsByCard = rankedMonthsByCard;
		boolean reduced = false;
		int reductionRounds = 0;
		SearchSpaceReducer.RoundProgressListener listener =
				progressListener != null ? progressListener : SearchSpaceReducer.RoundProgressListener.NO_OP;
		if (reducer != null) {
			long n = AutoPlacementSearch.searchSpaceSize(rankedMonthsByCard);
			if (n > nTarget) {
				SearchSpaceReducer.Reduction reduction = reducer.reduce(new SearchSpaceReducer.ReductionRequest(
						policy.profileType(), rankedMonthsByCard, scoresByCard, nTarget, nFloor), listener);
				if (reduction.applied()) {
					effectiveMonthsByCard = reduction.reducedMonthsByCard();
					reduced = true;
					reductionRounds = reduction.rounds();
				}
			}
		}
		// 축소를 탔든(REDUCING) 건너뛰었든 여기서부터 전수 탐색이다 — 호출자가 단계를
		// CALCULATING 으로 되돌린다(AI-012, REVIEW HIGH-1 정정). 이 신호가 없으면 축소가
		// 끝난 뒤에도 phase 가 REDUCING 3/3 에 멈춰 진행률이 100% 인 채로 탐색이 돈다.
		listener.onSearchStarted();

		AutoPlacementSearch.Input input = new AutoPlacementSearch.Input(
				fixedCards, effectiveMonthsByCard, effectsByCard, baselineInput, latestCoveredMonth, policy,
				baselineRevenue, baselineOperatingExpense, storeReserveWish, tolerance, reduced,
				// 예산 소진과 취소를 같은 신호로 합친다 — 탐색은 "더 볼지 말지"만 알면 되고,
				// 왜 멈췄는지는 호출자가 searchComplete=false 와 Job 상태로 구분한다(FR-JOB-008).
				() -> !clock.instant().isBefore(deadline)
						|| (cancelled != null && cancelled.getAsBoolean()),
				cards.stream().collect(java.util.stream.Collectors.toMap(CardSnapshot::cardId, c -> c)));

		return new ExecutionResult(AutoPlacementSearch.run(input), reductionRounds);
	}

	/** {@link #rankMonths}의 결과 — 열거 순서와, AI-003 Track B로 보낼 (월, 점수)를 함께 낸다. */
	private record RankedCard(List<YearMonth> months, Map<YearMonth, CardMonthScore> scores) {
	}

	/**
	 * 카드 하나만 놓고 각 허용월의 단독 점수를 매겨 내림차순(좋은 월 먼저)으로 정렬한다.
	 * 전개 자체가 안 되는 월(분모 부재 등)은 맨 뒤로 보낸다 — 열거는 되지만 우선순위가 없다는 뜻.
	 */
	private static RankedCard rankMonths(
			CardSnapshot card,
			List<YearMonth> allowed,
			MonthlyProjectionInput baselineInput,
			YearMonth latestCoveredMonth,
			OperatingPolicy policy,
			Map<YearMonth, Money> baselineRevenueByMonth,
			List<Money> baselineRevenueList,
			Map<YearMonth, Money> baselineOperatingExpense,
			Money storeReserveWish) {

		record Scored(YearMonth month, boolean resolved, boolean hardConstraintSatisfied, CardMonthScore score) {
		}

		List<Scored> scored = new ArrayList<>(allowed.size());
		for (YearMonth month : allowed) {
			CardEffectExpander.Result expansion = CardEffectExpander.expand(
					card.effects(), PlacementSchedule.at(card, month), latestCoveredMonth, baselineRevenueByMonth, baselineOperatingExpense);
			if (!expansion.fullyResolved()) {
				scored.add(new Scored(month, false, false, null));
				continue;
			}
			CardMonthScore score = CardMonthScorer.score(
					baselineInput, expansion.entries(), policy, baselineRevenueList, storeReserveWish);
			scored.add(new Scored(month, true, !score.hasCashGap(), score));
		}

		scored.sort(Comparator
				.comparing((Scored s) -> !s.resolved()) // 전개 성공(false) 먼저
				.thenComparing(s -> !s.hardConstraintSatisfied()) // Cash Gap 없음(false) 먼저
				.thenComparing(s -> s.score() == null ? Money.ZERO : s.score().shortfallTotal() == null
						? Money.ZERO
						: s.score().shortfallTotal()) // 미달 합계 asc
				.thenComparing(Scored::month)); // 결정론적 동점 처리

		Map<YearMonth, CardMonthScore> scores = new LinkedHashMap<>();
		for (Scored s : scored) {
			// 전개 불가 월은 점수가 없다 — 정규화(CardMonthScoreNormalizer)에서 평가 불가로
			// 최하위 취급되도록 evaluable=false로 채운다. 0원 미달로 가장하지 않는다(BR-007).
			scores.put(s.month(), s.score() != null ? s.score() : new CardMonthScore(null, 0, Money.ZERO, false, false));
		}

		return new RankedCard(scored.stream().map(Scored::month).toList(), scores);
	}
}
