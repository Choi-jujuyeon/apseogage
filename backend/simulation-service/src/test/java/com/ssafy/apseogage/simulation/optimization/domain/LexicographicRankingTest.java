package com.ssafy.apseogage.simulation.optimization.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.apseogage.simulation.engine.domain.Money;
import com.ssafy.apseogage.simulation.optimization.domain.LexicographicRanking.KeepReserveCandidate;
import com.ssafy.apseogage.simulation.optimization.domain.LexicographicRanking.MaxRevenueCandidate;
import com.ssafy.apseogage.simulation.optimization.domain.LexicographicRanking.PlacementAssignment;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link LexicographicRanking} — 사전식 순위 + 1단계 허용오차 밴딩 (BE-033 Spec §5). */
class LexicographicRankingTest {

	private static List<PlacementAssignment> assignments(String cardId, int month) {
		return List.of(new PlacementAssignment(cardId, YearMonth.of(2026, month)));
	}

	@Test
	@DisplayName("허용오차 없이도 미달 합계가 가장 적은 후보가 1등이다 (가중합 아님)")
	void keepReserveWinnerByShortfallAlone() {
		var candidates = List.of(
				new KeepReserveCandidate("A", Money.of(500_000L), 5, Money.of(-100_000L), assignments("c1", 9)),
				new KeepReserveCandidate("B", Money.of(200_000L), 1, Money.of(-900_000L), assignments("c1", 3)));

		var ranked = LexicographicRanking.rankKeepReserve(candidates, BigDecimal.ZERO);

		assertThat(ranked.get(0).candidateId()).isEqualTo("B");
	}

	@Test
	@DisplayName("best 가 음수여도 밴드가 뒤집히지 않는다 (best*(1+e) 승수 방식이 아니라 |best|*e 오프셋 방식)")
	void toleranceBandDoesNotInvertForNegativeBest() {
		// best=-1,000,000. 5% 밴드는 |best|*0.05=50,000 만큼만 허용해야 한다 -> bandLimit=-950,000.
		// 승수 방식(best*1.05)이었다면 bandLimit=-1,050,000 이 되어 best 자신도 밴드 밖으로 밀려난다.
		var best = new KeepReserveCandidate("best", Money.of(-1_000_000L), 3, Money.of(-10_000L),
				assignments("c1", 9));
		var withinBand = new KeepReserveCandidate("within-band", Money.of(-960_000L), 1, Money.of(-5_000L),
				assignments("c1", 3));

		var ranked = LexicographicRanking.rankKeepReserve(List.of(best, withinBand), new BigDecimal("0.05"));

		// 둘 다 밴드 안이어야 하고, 2단계(최저 현금 여유)로 비교되어 within-band(-5,000)가 이긴다.
		assertThat(ranked.get(0).candidateId()).isEqualTo("within-band");
	}

	/**
	 * <b>2026-09-21 — 2·3단계 순서가 바뀌었다(FR-SCN-031, BE-047).</b> 유보 목표가 순현금흐름
	 * 기준이 되면서 통장 잔액이 1단계 기준에서 빠졌다 — 미달 합계가 같을 때 잔액을 2단계로 올려
	 * "현금이 더 두둑하게 남는 배치"가 이기게 한다. 미달 월 수는 그다음(3단계)이다.
	 */
	@Test
	@DisplayName("허용오차 밴드 안에서는 최저 현금 여유가 큰 후보가 이긴다 (미달 월 수가 더 많아도)")
	void toleranceBandPrefersHigherCashBufferWithinBand() {
		// best=500,000. 5% 밴드 = 525,000. 520,000 은 밴드 안 -> 2단계(최저 현금 여유)로 비교.
		var candidates = List.of(
				new KeepReserveCandidate("best-but-many-months", Money.of(500_000L), 5, Money.of(-10_000L),
						assignments("c1", 9)),
				new KeepReserveCandidate("slightly-worse-fewer-months", Money.of(520_000L), 1, Money.of(-50_000L),
						assignments("c1", 3)));

		var ranked = LexicographicRanking.rankKeepReserve(candidates, new BigDecimal("0.05"));

		assertThat(ranked.get(0).candidateId())
				.as("현금 여유(-10,000)가 (-50,000)보다 커서 미달 월 수(5개월)가 더 많아도 이긴다")
				.isEqualTo("best-but-many-months");
	}

	@Test
	@DisplayName("허용오차 밴드 안에서 최저 현금 여유가 같으면 미달 월 수가 적은 후보가 이긴다 (3단계)")
	void toleranceBandFallsBackToShortfallMonthCountWhenBufferTies() {
		var candidates = List.of(
				new KeepReserveCandidate("same-buffer-more-months", Money.of(500_000L), 5, Money.of(-10_000L),
						assignments("c1", 9)),
				new KeepReserveCandidate("same-buffer-fewer-months", Money.of(520_000L), 1, Money.of(-10_000L),
						assignments("c1", 3)));

		var ranked = LexicographicRanking.rankKeepReserve(candidates, new BigDecimal("0.05"));

		assertThat(ranked.get(0).candidateId()).isEqualTo("same-buffer-fewer-months");
	}

	@Test
	@DisplayName("밴드 밖 후보는 2·3단계 지표가 아무리 좋아도 밴드 안 후보보다 앞서지 않는다")
	void outOfBandCandidateNeverBeatsInBandCandidate() {
		var inBand = new KeepReserveCandidate("in-band", Money.of(500_000L), 3, Money.of(-1_000_000L),
				assignments("c1", 9));
		var outOfBand = new KeepReserveCandidate(
				"out-of-band-but-tempting", Money.of(2_000_000L), 0, Money.of(50_000_000L), assignments("c1", 1));

		var ranked = LexicographicRanking.rankKeepReserve(List.of(inBand, outOfBand), new BigDecimal("0.05"));

		assertThat(ranked.get(0).candidateId()).isEqualTo("in-band");
		assertThat(ranked.get(1).candidateId()).isEqualTo("out-of-band-but-tempting");
	}

	@Test
	@DisplayName("밴드 밖 후보끼리는 미달 합계 오름차순으로 비교된다")
	void outOfBandCandidatesSortedByShortfallAlone() {
		var best = new KeepReserveCandidate("best", Money.of(100_000L), 0, Money.ZERO, assignments("c1", 1));
		var worse = new KeepReserveCandidate("worse", Money.of(9_000_000L), 0, Money.of(100_000_000L),
				assignments("c1", 2));
		var worst = new KeepReserveCandidate("worst", Money.of(9_500_000L), 0, Money.of(999_000_000L),
				assignments("c1", 3));

		var ranked = LexicographicRanking.rankKeepReserve(List.of(worst, worse, best), BigDecimal.ZERO);

		assertThat(ranked).extracting(KeepReserveCandidate::candidateId).containsExactly("best", "worse", "worst");
	}

	@Test
	@DisplayName("완전 동점이면 실행 월 오름차순 -> 카드 ID 오름차순으로 결정론적으로 깬다")
	void tiesBrokenByExecutionMonthThenCardId() {
		var a = new KeepReserveCandidate("later-month", Money.of(0L), 0, Money.ZERO, assignments("card_z", 11));
		var b = new KeepReserveCandidate("earlier-month", Money.of(0L), 0, Money.ZERO, assignments("card_z", 3));

		var ranked = LexicographicRanking.rankKeepReserve(List.of(a, b), BigDecimal.ZERO);

		assertThat(ranked.get(0).candidateId()).isEqualTo("earlier-month");
	}

	@Test
	@DisplayName("입력 순서를 뒤집어도 1등이 바뀌지 않는다 (밴딩이 전체 1등 고정 기준이라 순서 무관)")
	void orderOfCandidatesDoesNotAffectWinner() {
		var candidates = List.of(
				new KeepReserveCandidate("A", Money.of(100L), 2, Money.of(10L), assignments("c1", 5)),
				new KeepReserveCandidate("B", Money.of(104L), 1, Money.of(20L), assignments("c1", 4)),
				new KeepReserveCandidate("C", Money.of(108L), 0, Money.of(999L), assignments("c1", 3)));
		var reversed = List.of(candidates.get(2), candidates.get(1), candidates.get(0));

		var rankedForward = LexicographicRanking.rankKeepReserve(candidates, new BigDecimal("0.05"));
		var rankedReversed = LexicographicRanking.rankKeepReserve(reversed, new BigDecimal("0.05"));

		assertThat(rankedForward.get(0).candidateId()).isEqualTo(rankedReversed.get(0).candidateId());
		assertThat(rankedForward).extracting(KeepReserveCandidate::candidateId)
				.containsExactlyElementsOf(
						rankedReversed.stream().map(KeepReserveCandidate::candidateId).toList());
	}

	@Test
	@DisplayName("MAX_REVENUE 는 계획 매출 합계가 큰 쪽이 이긴다 (잔액 합계 아님)")
	void maxRevenueWinnerByPlannedRevenue() {
		var lowRevenueHighBuffer =
				new MaxRevenueCandidate("low-revenue", Money.of(100_000_000L), Money.of(0L), Money.of(99_999_999L),
						assignments("c1", 9));
		var highRevenue =
				new MaxRevenueCandidate("high-revenue", Money.of(180_000_000L), Money.of(0L), Money.of(-500_000L),
						assignments("c1", 3));

		var ranked = LexicographicRanking.rankMaxRevenue(List.of(lowRevenueHighBuffer, highRevenue), BigDecimal.ZERO);

		assertThat(ranked.get(0).candidateId()).isEqualTo("high-revenue");
	}

	@Test
	@DisplayName("MAX_REVENUE 밴드 안에서는 운영손익이 큰 쪽이 이긴다")
	void maxRevenueToleranceBandPrefersBetterOperatingResult() {
		var candidates = List.of(
				new MaxRevenueCandidate("best-revenue-worse-result", Money.of(180_000_000L), Money.of(1_000_000L),
						Money.of(0L), assignments("c1", 9)),
				new MaxRevenueCandidate("slightly-less-revenue-better-result", Money.of(178_000_000L),
						Money.of(20_000_000L), Money.of(0L), assignments("c1", 3)));

		var ranked = LexicographicRanking.rankMaxRevenue(candidates, new BigDecimal("0.05"));

		assertThat(ranked.get(0).candidateId()).isEqualTo("slightly-less-revenue-better-result");
	}

	@Test
	@DisplayName("음수 허용오차는 거부한다")
	void rejectsNegativeTolerance() {
		assertThatThrownBy(() -> LexicographicRanking.rankKeepReserve(List.of(), new BigDecimal("-0.01")))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("빈 후보 목록은 빈 결과를 반환한다")
	void emptyCandidatesYieldEmptyResult() {
		assertThat(LexicographicRanking.rankKeepReserve(List.of(), BigDecimal.ZERO)).isEmpty();
		assertThat(LexicographicRanking.rankMaxRevenue(List.of(), BigDecimal.ZERO)).isEmpty();
	}
}
