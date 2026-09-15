package com.ssafy.apseogage.simulation.optimization.domain;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * (카드 × 허용월) 단독 점수로 정렬된 월 목록을 받아, "얼마나 양보했는가"의 합(랭크 합)이
 * 작은 층부터 결정론적으로 열거한다(BE-033 Spec §구현범위 3).
 *
 * <p>각 카드의 허용월은 이미 점수 내림차순으로 정렬돼 들어온다 — index 0이 그 카드의
 * 최선안이고, index가 커질수록 그 카드 입장에서는 양보한 안이다. 이 클래스는 그 순서만
 * 신뢰하며 점수 자체를 다시 보지 않는다(재계산하지 않는다).
 *
 * <p>같은 층 안에서는 카드 ID 오름차순으로 비교했을 때 월이 더 이른 조합을 앞에 둔다.
 * 60초 예산에 잘려도 "각 카드 최선안에서 k칸 이내로 양보한 조합은 전부 봤다"가 성립하도록
 * 한다 — 무작위 순회(옛 프로토타입 {@code Math.random()} 400회 시행)를 쓰지 않는다(NFR-002).
 */
public final class RankSumEnumerator {

	private RankSumEnumerator() {
	}

	/**
	 * @param rankedMonthsByCard 카드 ID -> 점수 내림차순 정렬된 허용월 목록. 잠긴 카드나
	 *     {@code USER_SELECTED} 카드는 크기 1(그 고정 월)로 넣는다 — 랭크합에 기여하지 않는다(BR-041).
	 * @return 랭크합이 작은 층부터, 같은 층 안에서는 카드 ID→월 오름차순으로 정렬된 조합의 순서열.
	 *     각 원소는 카드 ID -> 이번 조합에서 배정된 월
	 */
	public static Stream<Map<String, YearMonth>> enumerate(Map<String, List<YearMonth>> rankedMonthsByCard) {
		Objects.requireNonNull(rankedMonthsByCard, "rankedMonthsByCard");
		if (rankedMonthsByCard.isEmpty()) {
			return Stream.empty();
		}
		List<String> cardIds = rankedMonthsByCard.keySet().stream().sorted().toList();
		for (String cardId : cardIds) {
			List<YearMonth> months = rankedMonthsByCard.get(cardId);
			if (months == null || months.isEmpty()) {
				throw new IllegalArgumentException("카드 " + cardId + " 의 허용월 목록이 비어 있다");
			}
		}
		int maxRankSum =
				cardIds.stream().mapToInt(id -> rankedMonthsByCard.get(id).size() - 1).sum();

		return IntStream.rangeClosed(0, maxRankSum)
				.boxed()
				.flatMap(layer -> layer(cardIds, rankedMonthsByCard, layer).stream());
	}

	private static List<Map<String, YearMonth>> layer(
			List<String> cardIds, Map<String, List<YearMonth>> rankedMonthsByCard, int targetSum) {
		int[] suffixMaxRank = new int[cardIds.size() + 1];
		for (int i = cardIds.size() - 1; i >= 0; i--) {
			suffixMaxRank[i] = suffixMaxRank[i + 1] + rankedMonthsByCard.get(cardIds.get(i)).size() - 1;
		}

		List<int[]> rankTuples = new ArrayList<>();
		generateRankTuples(cardIds, rankedMonthsByCard, suffixMaxRank, 0, targetSum, new int[cardIds.size()], rankTuples);

		List<Map<String, YearMonth>> combos = new ArrayList<>(rankTuples.size());
		for (int[] ranks : rankTuples) {
			Map<String, YearMonth> combo = new LinkedHashMap<>();
			for (int i = 0; i < cardIds.size(); i++) {
				combo.put(cardIds.get(i), rankedMonthsByCard.get(cardIds.get(i)).get(ranks[i]));
			}
			combos.add(combo);
		}
		combos.sort((a, b) -> {
			for (String cardId : cardIds) {
				int cmp = a.get(cardId).compareTo(b.get(cardId));
				if (cmp != 0) {
					return cmp;
				}
			}
			return 0;
		});
		return combos;
	}

	private static void generateRankTuples(
			List<String> cardIds,
			Map<String, List<YearMonth>> rankedMonthsByCard,
			int[] suffixMaxRank,
			int index,
			int remaining,
			int[] current,
			List<int[]> out) {
		if (index == cardIds.size()) {
			if (remaining == 0) {
				out.add(current.clone());
			}
			return;
		}
		int maxRankHere = rankedMonthsByCard.get(cardIds.get(index)).size() - 1;
		int upperBound = Math.min(maxRankHere, remaining);
		for (int rank = 0; rank <= upperBound; rank++) {
			int rest = remaining - rank;
			if (rest > suffixMaxRank[index + 1]) {
				continue; // 나머지 카드들의 최대 랭크 합으로도 못 채우는 배정은 스킵한다
			}
			current[index] = rank;
			generateRankTuples(cardIds, rankedMonthsByCard, suffixMaxRank, index + 1, rest, current, out);
		}
	}
}
