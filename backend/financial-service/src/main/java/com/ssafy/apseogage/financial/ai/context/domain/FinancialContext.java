package com.ssafy.apseogage.financial.ai.context.domain;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 챗봇에 넘기는 금융 Safe Context ({@code FIN-I02} 응답).
 *
 * <p><b>원문 거래를 담을 필드가 없다.</b> 계좌번호·거래 상대방 실명·카드번호를 담을
 * 자리가 없으면 실수로 보낼 수도 없다 (`NFR-034`, `FR-AI-019`, `NFR-032`).
 *
 * <p>금액은 모두 <b>원 단위 정수</b>다 (`FR-NORM-003`). 비율만 소수점을 쓴다.
 *
 * @param from                기간 시작 (포함)
 * @param to                  기간 종료 (포함)
 * @param twinVersionId       근거 Twin 내부 PK
 * @param versionNo           근거 Twin 버전 번호. 계약의 {@code twinVersion} 이 이 값이다 (`OQ-014`)
 * @param asOf                데이터 기준 시각
 * @param sourceSyncedAt      원자료 마지막 동기화 시각
 * @param currentCashBalance  현재 현금 잔액
 * @param monthly             월별 집계. 데이터가 없는 달은 없다
 * @param unclassifiedCount   미분류 거래 수
 * @param unmatchedCount      미대사 정산 수
 */
public record FinancialContext(
		LocalDate from,
		LocalDate to,
		long twinVersionId,
		long versionNo,
		OffsetDateTime asOf,
		OffsetDateTime sourceSyncedAt,
		long currentCashBalance,
		List<Monthly> monthly,
		int unclassifiedCount,
		int unmatchedCount) {

	public FinancialContext {
		Objects.requireNonNull(from, "from");
		Objects.requireNonNull(to, "to");
		monthly = List.copyOf(Objects.requireNonNullElse(monthly, List.of()));
	}

	/**
	 * 한 달의 확정 실적.
	 *
	 * @param month             `YYYY-MM`
	 * @param materialCostRatio 재료비 비중. <b>매출이 0이면 {@code null}</b> —
	 *                          0으로 나눈 값을 억지로 채우면 근거 없는 수치가 답변에 들어간다
	 */
	public record Monthly(
			String month,
			long cashIn,
			long cashOut,
			long netCashFlow,
			long sales,
			long materialCost,
			long laborCost,
			long rent,
			Double materialCostRatio) {
	}
}
