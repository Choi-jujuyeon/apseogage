package com.ssafy.apseogage.financial.pattern.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 탐지가 만든 반복 후보 하나 (FR-NORM-004, FR-NORM-005).
 *
 * <h2>분류가 없는 이유</h2>
 * Spec 핵심 설계 2 가 층을 나눈다 — 1 은 반복성 탐지(결정론), 2 는 Rule 카테고리 판정,
 * 3 은 AI 의미 판정이다. 이 record 는 <b>1 의 산출물</b>이고 숫자만 담는다.
 * {@code suggestedCategory} · {@code categorySource} · {@code needsReview} 는 2 가
 * 얹는다. 아직 만들지 않은 값을 {@code UNCLASSIFIED} 로 채워두면 "Rule 이 판정했지만
 * 못 정했다"와 "Rule 이 아직 돌지 않았다"를 구분할 수 없게 된다.
 *
 * <h2>{@code endsAt} 이 없는 이유</h2>
 * 계약에는 {@code endsAt}(반복 종료 예정일)이 있지만 <b>탐지가 알 수 없는 값</b>이다.
 * 과거 거래만 보고 "이 반복이 언제 끝나는지"를 만들면 근거 없는 숫자가 된다 (BR-013).
 * 대출 상환 회차나 계약 종료일처럼 외부에서 들어오는 값이며, 그것을 다루는 것은 이
 * 작업 범위가 아니다.
 *
 * <p>급여성 수취인 수(FR-NORM-007)도 여기 없다. 급여라는 판정이 있어야 셀 수 있고,
 * 그 판정은 2 의 몫이다.
 *
 * <h2>금액이 섞였는지는 숫자로 판단한다</h2>
 * 탐지는 거래처당 후보 하나를 만든다. 한 거래처에 성격이 다른 반복이 함께 있으면
 * {@link #averageAmount()} 가 두 흐름의 혼합이 된다 — 매주 10 만원 13 건과 매월 100 만원
 * 3 건이면 268,750 원이다. 그 값을 확정된 평균처럼 내보내면 사용자가 검산할 수 없다.
 *
 * <p>{@link #amountsLookMixed()} 가 그 사실을 알린다. <b>어떤 반복인지 해석하는 것이
 * 아니라 금액이 흩어져 있다는 데이터상의 사실</b>이므로 1 층에 둔다.
 *
 * @param key                     동일성 키 (Spec 핵심 설계 5)
 * @param periodicity             주기와 간격 일관성
 * @param averageAmount           평균 금액. 원 단위 정수 (FR-NORM-003)
 * @param amountVariance          금액의 표본표준편차 (Spec 핵심 설계 4)
 * @param occurrenceCount         발생 횟수. {@code evidenceEventIds.size()} 와 같다
 * @param firstOccurredOn         가장 이른 발생일
 * @param lastOccurredOn          가장 늦은 발생일
 * @param nextExpectedOn          기준일 이후 다음 예상 발생일
 * @param detectionConfidenceBasisPoints 반복성 신뢰도. 0~10000
 * @param evidenceEventIds        근거 거래 (FR-NORM-005). 발생일 오름차순
 */
public record DetectedCandidate(
		CandidateKey key,
		Periodicity periodicity,
		long averageAmount,
		long amountVariance,
		int occurrenceCount,
		LocalDate firstOccurredOn,
		LocalDate lastOccurredOn,
		LocalDate nextExpectedOn,
		int detectionConfidenceBasisPoints,
		List<Long> evidenceEventIds) implements Comparable<DetectedCandidate> {

	private static final Comparator<DetectedCandidate> ORDER =
			Comparator.comparing(DetectedCandidate::key);

	public DetectedCandidate {
		Objects.requireNonNull(key, "key");
		Objects.requireNonNull(periodicity, "periodicity");
		Objects.requireNonNull(firstOccurredOn, "firstOccurredOn");
		Objects.requireNonNull(lastOccurredOn, "lastOccurredOn");
		Objects.requireNonNull(nextExpectedOn, "nextExpectedOn");
		Objects.requireNonNull(evidenceEventIds, "evidenceEventIds");
		evidenceEventIds = List.copyOf(evidenceEventIds);
		if (occurrenceCount != evidenceEventIds.size()) {
			throw new IllegalArgumentException(
					"발생 횟수와 근거 거래 수가 다르다 — 한쪽이 틀렸다: "
							+ occurrenceCount + " vs " + evidenceEventIds.size());
		}
	}

	/**
	 * 이 값 이상이면 금액이 한 가지를 설명하지 못한다고 본다. 변동계수 50 % 다.
	 *
	 * <p>요구사항에 값이 없어 여기서 고정한다. 실제 사례로 경계를 확인했다.
	 * <pre>
	 *   완전 정액                              0.0 %
	 *   임대료 인상 (2.5M 3 회 → 2.6M 3 회)     2.1 %
	 *   공과금형 변동                           6.9 %
	 *   상여 있는 급여 (2M 5 회 + 4M 1 회)      35.0 %
	 *   월세와 청소료 혼합                     100.0 % (상한)
	 * </pre>
	 * 정상적으로 금액이 흔들리는 반복은 35 % 아래에 모이고, 서로 다른 반복이 섞인 경우만
	 * 50 % 를 넘는다.
	 */
	public static final int MIXED_AMOUNT_THRESHOLD_BASIS_POINTS = 5_000;

	/**
	 * 반복성 신뢰도를 {@code DECIMAL(5,4)} 자리수로 노출한다.
	 *
	 * <p>내부는 정수 basis point 다. 여기서만 {@link BigDecimal} 로 바꾸는 이유는
	 * 컬럼과 응답의 자리수가 소수점 4 자리이기 때문이다. 계산에는 쓰지 않는다.
	 */
	public BigDecimal detectionConfidence() {
		return BigDecimal.valueOf(detectionConfidenceBasisPoints, 4);
	}

	/**
	 * 금액의 변동계수 (0~10000). {@code amountVariance / averageAmount} 다.
	 *
	 * <p>이미 계산한 두 값의 비율이므로 새 산식이 아니다. 정수로만 계산하고 10000 에서
	 * 상한을 둔다 — 평균보다 편차가 큰 경우가 실제로 있고, 그때 비율의 크기 자체는 더
	 * 알려주는 것이 없다.
	 *
	 * <p>평균이 0 이면 0 이다. 금액 0 원 거래만 모인 반복은 편차도 0 이다.
	 */
	public int amountVariationBasisPoints() {
		if (averageAmount == 0L) {
			return 0;
		}
		long ratio = amountVariance * 10_000L / averageAmount;
		return (int) Math.min(ratio, 10_000L);
	}

	/**
	 * 금액이 한 가지를 설명하지 못하는가 (FR-NORM-013).
	 *
	 * <p>참이면 {@link #averageAmount()} 를 확정된 평균으로 제시하지 않는다.
	 * `REC-01` 은 {@code needsReview} 와 {@code reviewReason = MIXED_AMOUNTS} 로 내린다.
	 */
	public boolean amountsLookMixed() {
		return amountVariationBasisPoints() >= MIXED_AMOUNT_THRESHOLD_BASIS_POINTS;
	}

	@Override
	public int compareTo(DetectedCandidate other) {
		return ORDER.compare(this, other);
	}
}
