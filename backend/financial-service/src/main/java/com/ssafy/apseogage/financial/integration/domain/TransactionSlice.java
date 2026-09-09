package com.ssafy.apseogage.financial.integration.domain;

import java.util.List;

/**
 * 한 번의 거래 조회 결과. 목록과 "실제로 무엇을 받았는지" 를 함께 반환한다.
 *
 * <p>{@code List<NormalizedTransaction>} 만 돌려주면 호출자가 실제 수집 구간을 다시
 * 계산해야 하고, 계산하지 않으면 FR-DATA-002 표기가 조용히 빠진다.
 */
public record TransactionSlice(List<NormalizedTransaction> transactions, CollectionWindow window) {

	/** 2회 실행 불변 검증(FR-DATA-011)에 쓰는 합계. */
	public long totalAmount() {
		return transactions.stream().mapToLong(NormalizedTransaction::amount).sum();
	}
}
