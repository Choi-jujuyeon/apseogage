package com.ssafy.apseogage.financial.pattern.domain;

import java.math.BigInteger;
import java.util.List;

/**
 * 정수 표본의 평균과 표본표준편차 (FR-NORM-003, FR-NORM-004).
 *
 * <p>금액과 발생 간격에 모두 쓴다. 둘 다 정수이고 둘 다 "평균에서 얼마나 흔들리는가"를
 * 물어보기 때문이다.
 *
 * <h2>왜 {@code double} 을 쓰지 않는가</h2>
 * FR-NORM-003 이 원 단위 정수를 요구하고, FR-NORM-004 가 <b>재현 가능한</b> 탐지를
 * 요구한다. 계산 경로에 실수가 끼면 "같은 입력 → 같은 값"을 증명하는 대신 오차 허용
 * 범위를 논의하게 된다. 여기서는 그 논의가 필요 없도록 정수만 쓴다.
 *
 * <h2>왜 {@link BigInteger} 로 누적하는가</h2>
 * 편차의 제곱을 더한다. 금액이 1000억(10^11)이면 제곱이 10^22 이고 100건만 모여도
 * {@code long} 의 상한(약 9.2 × 10^18)을 조용히 넘는다. 넘친 값은 예외도 없이 음수가
 * 되어 편차가 0 으로 보고된다 — 가장 나쁜 종류의 버그다.
 *
 * <p>{@code BigDecimal} 이 아니라 {@code BigInteger} 다. 소수를 도입하는 것이 아니라
 * 정수의 자리수 한계를 없애는 것이다.
 *
 * <h2>반올림 규약 — 마지막에 한 번만</h2>
 * Spec 핵심 설계 4 가 정한 식은 다음과 같다.
 * <pre>
 *   n &gt;= 2 :  round( sqrt( sum((xi - mean)^2) / (n - 1) ) )
 *   n  = 1 :  0
 * </pre>
 * 이 식은 정수 나눗셈의 처리를 정하지 않는다. 버림과 반올림이 경계값에서 다른 답을
 * 내므로 <b>여기서 평가 순서를 고정한다.</b>
 * <ol>
 *   <li>{@code mean} = {@code sum / n} 을 <b>반올림</b>한 정수
 *   <li>{@code sumSq} = {@code sum((xi - mean)^2)} — 위 정수 평균 기준
 *   <li>{@code q} = {@code sumSq / (n - 1)} 을 <b>반올림</b>
 *   <li>결과 = {@code sqrt(q)} 를 <b>가장 가까운 정수로</b>
 * </ol>
 * 편차를 <i>실수</i> 평균이 아니라 <i>저장되는 정수</i> 평균에서 재는 이유는, 화면과
 * DB 가 보는 평균이 그 정수이기 때문이다. 표시값과 편차의 기준이 다르면 사용자가
 * 검산할 수 없다.
 *
 * <p>중간 반올림은 3번과 4번 두 곳뿐이고, 둘 다 식이 요구하는 지점이다. 누적 오차가
 * 쌓이는 반복 반올림은 없다.
 */
public final class SampleStatistics {

	private final int count;
	private final long mean;
	private final long standardDeviation;

	private SampleStatistics(int count, long mean, long standardDeviation) {
		this.count = count;
		this.mean = mean;
		this.standardDeviation = standardDeviation;
	}

	/**
	 * 표본을 계산한다.
	 *
	 * @param values 표본. 비어 있으면 안 된다. 음수를 허용하지만 금액에는 쓰지 않는다
	 *               — 금액은 방향을 {@link Direction} 으로 표현하고 절댓값만 담는다
	 * @throws IllegalArgumentException 표본이 비어 있을 때
	 * @throws ArithmeticException      합이 {@code long} 을 넘칠 때. 조용히 틀린 값을
	 *                                  내는 것보다 터지는 편이 낫다
	 */
	public static SampleStatistics of(long... values) {
		if (values == null || values.length == 0) {
			throw new IllegalArgumentException("표본이 비어 있다 — 평균을 정의할 수 없다");
		}

		int n = values.length;
		long sum = 0L;
		for (long v : values) {
			sum = Math.addExact(sum, v);
		}
		long mean = divideRounded(sum, n);

		if (n == 1) {
			return new SampleStatistics(1, mean, 0L);
		}

		BigInteger sumSq = BigInteger.ZERO;
		for (long v : values) {
			BigInteger deviation = BigInteger.valueOf(Math.subtractExact(v, mean));
			sumSq = sumSq.add(deviation.multiply(deviation));
		}
		BigInteger q = divideRounded(sumSq, BigInteger.valueOf(n - 1L));

		return new SampleStatistics(n, mean, sqrtRounded(q));
	}

	/** {@link #of(long...)} 의 목록 형태. */
	public static SampleStatistics of(List<Long> values) {
		if (values == null || values.isEmpty()) {
			throw new IllegalArgumentException("표본이 비어 있다 — 평균을 정의할 수 없다");
		}
		long[] array = new long[values.size()];
		for (int i = 0; i < array.length; i++) {
			array[i] = values.get(i);
		}
		return of(array);
	}

	/** 표본 크기. */
	public int count() {
		return count;
	}

	/** 반올림한 정수 평균. */
	public long mean() {
		return mean;
	}

	/** 표본표준편차. {@code n = 1} 이면 0 이다. */
	public long standardDeviation() {
		return standardDeviation;
	}

	/**
	 * 음수·양수 모두에서 0 에서 먼 쪽으로 반올림한다 (HALF_UP).
	 *
	 * <p>{@code (2a + b) / 2b} 형태를 쓴다. 실수를 거치지 않고 반올림하는 정수 관용구다.
	 */
	private static long divideRounded(long dividend, long divisor) {
		long twiceDividend = Math.multiplyExact(dividend, 2L);
		long twiceDivisor = Math.multiplyExact(divisor, 2L);
		long adjusted = dividend >= 0
				? Math.addExact(twiceDividend, divisor)
				: Math.subtractExact(twiceDividend, divisor);
		return adjusted / twiceDivisor;
	}

	/** {@link #divideRounded(long, long)} 의 {@link BigInteger} 형태. 편차 제곱합은 음수가 아니다. */
	private static BigInteger divideRounded(BigInteger dividend, BigInteger divisor) {
		BigInteger two = BigInteger.TWO;
		return dividend.multiply(two).add(divisor).divide(divisor.multiply(two));
	}

	/**
	 * 가장 가까운 정수로 반올림한 제곱근.
	 *
	 * <p>{@code Math.sqrt} 를 쓰지 않는다. IEEE 754 의 제곱근은 정확히 반올림되지만,
	 * 결과를 {@code long} 으로 되돌릴 때 {@code x.5} 경계에서 어느 쪽으로 갈지가
	 * 부동소수점 표현에 달린다. 정수만 쓰면 그 경계가 명시적이 된다.
	 *
	 * <p>{@code r = floor(sqrt(v))} 일 때 올림 조건은 {@code sqrt(v) - r >= 0.5} 이고,
	 * 양변을 정수로 옮기면 {@code v - r^2 > r} 이다.
	 */
	private static long sqrtRounded(BigInteger v) {
		BigInteger floor = v.sqrt();
		BigInteger remainder = v.subtract(floor.multiply(floor));
		BigInteger result = remainder.compareTo(floor) > 0 ? floor.add(BigInteger.ONE) : floor;
		return result.longValueExact();
	}
}
