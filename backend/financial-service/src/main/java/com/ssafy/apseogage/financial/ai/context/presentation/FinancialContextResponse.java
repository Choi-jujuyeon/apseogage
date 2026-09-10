package com.ssafy.apseogage.financial.ai.context.presentation;

import com.ssafy.apseogage.financial.ai.context.domain.FinancialContext;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * {@code FIN-I02} 응답 본문.
 *
 * <p>도메인 record 를 그대로 직렬화하지 않는다. 도메인은 집계에 편한 평탄한 모양이고
 * 계약은 {@code period}·{@code basis}·{@code coverage} 로 묶인 모양이다 — 도메인을
 * 고칠 때 계약이 따라 흔들리면 소비자(Simulation)가 같이 깨진다.
 *
 * <p><b>원문 거래를 담을 필드가 없다.</b> 이 응답이 그대로 Safe Context 가 되어 LLM
 * 프롬프트에 들어가므로, 담을 자리가 없어야 실수로도 나가지 않는다
 * ({@code NFR-034}, {@code FR-AI-019}).
 */
public record FinancialContextResponse(
		Period period,
		Basis basis,
		List<Monthly> monthly,
		long currentCashBalance,
		Coverage coverage) {

	public record Period(LocalDate from, LocalDate to) {
	}

	/**
	 * 근거 Twin.
	 *
	 * <p>{@code twinVersionId}(내부 PK)와 {@code versionNo}(버전 번호)를 <b>둘 다</b> 준다.
	 * 소비자는 감사 로그에 PK 를, 사용자 화면 근거 표기에 버전 번호를 쓴다 ({@code OQ-014}).
	 */
	public record Basis(
			long twinVersionId,
			long versionNo,
			OffsetDateTime asOf,
			OffsetDateTime sourceSyncedAt) {
	}

	/**
	 * 한 달의 확정 실적.
	 *
	 * @param materialCostRatio 재료비 비중. <b>매출 0이면 {@code null}</b> — 억지로 0을
	 *                          채우면 근거 없는 수치가 답변에 들어간다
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

	/**
	 * 데이터 완전성.
	 *
	 * <p><b>0이어도 반환한다.</b> 감추면 답변이 거짓이 된다 — 미분류 거래가 40건인데
	 * "8월 순현금흐름 +124만원"만 말하면 사용자는 완전한 수치로 믿는다.
	 */
	public record Coverage(int unclassifiedTransactionCount, int unmatchedSettlementCount) {
	}

	/** 도메인 결과를 계약 모양으로 옮긴다. */
	public static FinancialContextResponse from(FinancialContext c) {
		return new FinancialContextResponse(
				new Period(c.from(), c.to()),
				new Basis(c.twinVersionId(), c.versionNo(), c.asOf(), c.sourceSyncedAt()),
				c.monthly().stream()
						.map(m -> new Monthly(m.month(), m.cashIn(), m.cashOut(), m.netCashFlow(),
								m.sales(), m.materialCost(), m.laborCost(), m.rent(),
								m.materialCostRatio()))
						.toList(),
				c.currentCashBalance(),
				new Coverage(c.unclassifiedCount(), c.unmatchedCount()));
	}
}
