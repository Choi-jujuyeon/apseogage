package com.ssafy.apseogage.financial.pattern.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * 같은 날 여러 수취인에게 나가는 묶음을 찾는다 (AI-001, FR-NORM-007).
 *
 * <p>{@link RecurringDetector} 가 상대방별로 만든 후보를 입력으로 받는 <b>후처리</b>다.
 * 탐지를 다시 하지 않는다.
 *
 * <h2>왜 별도 단계인가</h2>
 * 급여는 사람마다 계좌가 다르다. 상대방으로 묶으면 6 명이 6 개의 후보가 되고,
 * FR-NORM-007 이 요구하는 <i>"급여성 반복 수취인 수"</i> 를 셀 수 없다. 사람 이름
 * ({@code 박○○}) 에는 걸릴 키워드도 없으므로 <b>날짜 구조</b>가 유일한 신호다.
 *
 * <h2>묶는 조건</h2>
 * <ul>
 *   <li>같은 사업자·매장
 *   <li>주기가 {@link Frequency#MONTHLY}
 *   <li>{@code expectedDayOfMonth} 가 <b>정확히</b> 같다
 *   <li>서로 다른 상대방이 {@link PayeeCluster#MINIMUM_PAYEES} 명 이상
 * </ul>
 *
 * <h2>일부러 넣지 않은 조건</h2>
 * <b>금액 유사성을 요구하지 않는다.</b> 점장 500 만원과 알바 80 만원은 둘 다 급여다.
 * 유사성을 조건에 넣으면 실제 급여가 잡히지 않는다.
 *
 * <p><b>날짜에 허용 오차를 두지 않는다.</b> 25 일 급여가 주말이면 24 일이나 27 일로
 * 밀리므로 오차를 허용하고 싶어진다. 그러나 오차를 두면 25·26·27 이 사슬로 이어져
 * 어디서 끊는지가 입력 순서에 달리고, 묶기가 <b>비결정적</b>이 된다 (FR-NORM-004).
 * 정확 일치로 두고 놓치는 경우는 사용자 확인에 맡긴다.
 *
 * <h2>{@code MONTHLY} 만 묶는 이유</h2>
 * {@code expectedDayOfMonth} 가 {@code MONTHLY} 에만 있다. 주급 급여를 묶으려면 요일
 * 신호가 필요한데 {@link Periodicity} 가 그 값을 갖고 있지 않다. 필요해지면 그때
 * {@code Periodicity} 에 요일을 더한다 — 지금 넣으면 쓰지 않는 값이 생긴다.
 */
public final class PayeeClusterer {

	private PayeeClusterer() {
	}

	/**
	 * 후보 목록에서 같은 날 여러 수취인 묶음을 찾는다.
	 *
	 * @param candidates {@link RecurringDetector#detect} 의 결과
	 * @return 원본 후보를 <b>그대로 담은</b> 결과와 묶음 목록
	 */
	public static ClusteringResult cluster(List<DetectedCandidate> candidates) {
		Objects.requireNonNull(candidates, "candidates");

		// TreeMap 인 이유는 결정론이다 — 묶음 순서가 실행마다 달라지면
		// 같은 입력에서 같은 결과가 나온다는 것을 증명할 수 없다 (FR-NORM-004).
		Map<PayeeClusterKey, List<DetectedCandidate>> byDay = new TreeMap<>();
		for (DetectedCandidate candidate : candidates) {
			clusterKeyOf(candidate).ifPresent(key ->
					byDay.computeIfAbsent(key, unused -> new ArrayList<>()).add(candidate));
		}

		List<PayeeCluster> clusters = new ArrayList<>();
		for (Map.Entry<PayeeClusterKey, List<DetectedCandidate>> entry : byDay.entrySet()) {
			if (distinctPayees(entry.getValue()) >= PayeeCluster.MINIMUM_PAYEES) {
				clusters.add(PayeeCluster.of(entry.getKey(), entry.getValue()));
			}
		}
		clusters.sort(null);

		return new ClusteringResult(candidates, clusters);
	}

	private static java.util.Optional<PayeeClusterKey> clusterKeyOf(DetectedCandidate candidate) {
		if (candidate.key().frequency() != Frequency.MONTHLY) {
			return java.util.Optional.empty();
		}
		MerchantGroup group = candidate.key().group();
		return java.util.Optional.of(new PayeeClusterKey(
				group.businessId(),
				group.storeId(),
				Frequency.MONTHLY,
				candidate.periodicity().expectedDayOfMonth()));
	}

	/**
	 * 서로 다른 상대방 수.
	 *
	 * <p>후보 수를 그대로 세지 않는다. 같은 상대방이 같은 날 두 후보로 갈릴 일은
	 * {@link CandidateKey} 상 없지만, 세는 대상이 <b>사람 수</b> 라는 것을 코드가
	 * 말해두는 편이 낫다 — FR-NORM-007 이 세라고 한 것은 수취인이다.
	 */
	private static long distinctPayees(List<DetectedCandidate> members) {
		return members.stream()
				.map(member -> member.key().group().merchantNameNormalized())
				.distinct()
				.count();
	}
}
