package com.ssafy.apseogage.simulation.optimization.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.simulation.card.domain.CardSnapshot;
import com.ssafy.apseogage.simulation.optimization.infrastructure.JdbcOptimizationRunRepository.PersistedCandidate;
import com.ssafy.apseogage.simulation.optimization.presentation.OptimizationResultController.PlanDto;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@link PlanDto#of} — OPT-02 {@code plans[]} 조립, 특히 {@code duplicateAcrossProfiles}
 * 판정(리뷰 H-1 회귀 테스트). K=20 저장 상한 안에서 같은 배치가 다른 순위로 두 관점에 각각
 * 나타나는 것은 정상이므로 "다른 관점의 아무 행"과 비교하면 안 되고, 반드시 다른 관점의
 * {@code selected=true}(=1등) 행과만 비교해야 한다.
 */
class OptimizationResultControllerPlanDtoTest {

	private static PersistedCandidate row(
			String candidateId, int rank, boolean selected, String perspective, boolean isDuplicate,
			Map<String, String> modifiedConditions) {
		return new PersistedCandidate(
				candidateId, rank, selected, perspective, isDuplicate, "reason", modifiedConditions,
				selected ? "res_" + candidateId : null,
				selected ? 1_000_000L : null, selected ? 500_000L : null, selected ? 1_000_000L : null, null,
				// AI-005 — 설명이 없는 것이 이 테스트의 기본값이다. duplicateAcrossProfiles 판정은
				// 설명 유무와 무관하다.
				null, List.of());
	}

	@Test
	@DisplayName("두 관점 1등이 다른 배치면 duplicateAcrossProfiles=false — 다른 순위에 같은 배치가 있어도 오판정하지 않는다")
	void notDuplicateWhenTopsDifferEvenIfSameBatchAppearsAtLowerRank() {
		Map<String, String> keepTop = Map.of("card_a", "2026-10");
		Map<String, String> revenueTop = Map.of("card_a", "2026-11");
		List<PersistedCandidate> candidates = List.of(
				row("kr_1", 1, true, "KEEP_RESERVE", false, keepTop),
				row("kr_2", 2, false, "KEEP_RESERVE", false, revenueTop), // KEEP_RESERVE 2등이 MAX_REVENUE 1등과 같은 배치
				row("mr_1", 1, true, "MAX_REVENUE", false, revenueTop),
				row("mr_2", 2, false, "MAX_REVENUE", false, keepTop)); // MAX_REVENUE 2등이 KEEP_RESERVE 1등과 같은 배치

		List<PlanDto> plans = PlanDto.of(candidates, Map.of());

		assertThat(plans).hasSize(2);
		assertThat(plans).allSatisfy(p -> assertThat(p.duplicateAcrossProfiles())
				.as("리뷰 H-1 — 다른 관점의 비선택 형제 행과 같아도 1등끼리 다르면 병합하지 않는다")
				.isFalse());
	}

	@Test
	@DisplayName("두 관점 1등이 같은 배치면 duplicateAcrossProfiles=true")
	void duplicateWhenBothTopsShareTheSameBatch() {
		Map<String, String> sameBatch = Map.of("card_a", "2026-10");
		List<PersistedCandidate> candidates = List.of(
				row("kr_1", 1, true, "KEEP_RESERVE", false, sameBatch),
				row("mr_1", 1, false, "MAX_REVENUE", true, sameBatch)); // 병합돼 selected=false, is_duplicate=true

		List<PlanDto> plans = PlanDto.of(candidates, Map.of());

		assertThat(plans).hasSize(1);
		assertThat(plans.get(0).perspective()).isEqualTo("KEEP_RESERVE");
		assertThat(plans.get(0).duplicateAcrossProfiles()).isTrue();
	}

	@Test
	@DisplayName("changes[]는 자동 배치 카드의 변경만, kept[]는 잠금·직접 선택 카드만 담는다")
	void changesAndKeptSeparateAutoPlacedFromFixedCards() {
		Map<String, CardSnapshot> cardsById = new LinkedHashMap<>();
		cardsById.put("card_a", CardSnapshot.builder().cardId("card_a").title("광고").locked(false).build());
		cardsById.put("card_locked", CardSnapshot.builder().cardId("card_locked").title("직원 채용").locked(true).build());
		List<PersistedCandidate> candidates =
				List.of(row("c1", 1, true, "KEEP_RESERVE", false, Map.of("card_a", "2026-12")));

		List<PlanDto> plans = PlanDto.of(candidates, cardsById);

		assertThat(plans).hasSize(1);
		PlanDto plan = plans.get(0);
		assertThat(plan.changes()).hasSize(1);
		assertThat(plan.changes().get(0).get("label")).isEqualTo("광고 실행 2026-12로 배치");
		assertThat(plan.kept()).hasSize(1);
		assertThat(plan.kept().get(0).get("label")).isEqualTo("직원 채용 유지(잠금)");
	}
}
