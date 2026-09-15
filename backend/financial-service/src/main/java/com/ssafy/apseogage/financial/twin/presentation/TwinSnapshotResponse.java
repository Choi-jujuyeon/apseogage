package com.ssafy.apseogage.financial.twin.presentation;

import com.ssafy.apseogage.financial.twin.application.TwinSnapshotService;
import com.ssafy.apseogage.financial.twin.infrastructure.TwinSnapshotReader;
import java.time.Instant;
import java.util.List;

/**
 * FIN-I01 응답 (BE-018).
 *
 * <p>필드명·타입을 계약(`api-spec/internal/financial.md` §FIN-I01)이 정한 그대로 쓴다.
 * Simulation 의 {@code RestTwinSnapshotClient} 가 이 이름들로 파싱하므로 바꾸면 그쪽이
 * 깨진다 — 그쪽 코드는 이 작업 범위가 아니다.
 *
 * <h2>{@code twinVersionId} 와 {@code versionNo} 를 둘 다 낸다</h2>
 * OQ-014 {@code RESOLVED} 의 핵심이다. {@code simulation.simulation_run} 은 내부 PK 를
 * 저장하는데 계약의 {@code twinVersion} 은 번호다. Simulation 은 {@code financial} 스키마를
 * 읽을 수 없어 번호↔id 변환 수단이 없으므로 두 값을 함께 넘겨 둘 다 저장하게 한다.
 *
 * <h2>원문 거래를 담지 않는다</h2>
 * 계좌번호·거래 상대방 실명·카드번호가 없다 (NFR-006, FR-AI-019). {@code flowId} 는
 * 내부 PK 가 아니라 Twin 버전 안에서만 안정적인 식별자다.
 *
 * <h2>{@code monthlyBaseline} 과 {@code debtSchedule} 이 없다</h2>
 * 둘 다 이번에 내지 않는다. 사유는 {@code limitations} 에 문장으로 실린다 —
 * 필드를 0 이나 빈 배열로 내면 "없다" 로 읽힌다.
 */
public record TwinSnapshotResponse(
		long twinVersionId,
		long versionNo,
		long businessId,
		Long storeId,
		Instant asOf,
		Instant sourceSyncedAt,
		String confidenceLevel,
		Integer dataCoverageDays,
		long currentCashBalance,
		Long debtBalance,
		List<String> limitations,
		List<RecurringFlow> recurringFlows,
		List<ExpectedFlow> expectedFlows,
		int unclassifiedTransactionCount,
		int unmatchedSettlementCount,
		MonthToDate monthToDate) {

	/**
	 * 반복 현금흐름 한 건.
	 *
	 * @param invalidDayPolicy 29~31일이 없는 달의 처리. 계약이 "MVP 는
	 *                         {@code LAST_CALENDAR_DAY}" 로 고정해 뒀다
	 * @param effectiveTo      효력 종료. {@code recurring_pattern} 에 그 컬럼이 없어
	 *                         언제나 {@code null} 이다 — 종료가 없다는 뜻이 아니라
	 *                         우리가 모른다는 뜻이고, 계약이 null 을 허용한다
	 */
	public record RecurringFlow(String flowId, String direction, String category, long amount,
			Integer dayOfMonth, String effectiveFrom, String effectiveTo, String invalidDayPolicy) {}

	/**
	 * 확정 예정 흐름 한 건.
	 *
	 * @param reconciliationStatus {@code UNMATCHED} 만 계산 대상이다. 대사는 BE-016 이
	 *                             하므로 지금은 만들어지는 예정이 전부 {@code UNMATCHED} 다
	 */
	public record ExpectedFlow(String flowId, String direction, String category, long amount,
			Instant expectedAt, String sourceType, String reconciliationStatus) {}

	/** 기준월 시작 잔액과 {@code asOf} 이전의 당월 실제 누적. 전부 원 단위 정수다. */
	public record MonthToDate(long monthStartBalance, long actualCashIn, long actualCashOut) {}

	/** MVP 고정값. 계약이 정해 둔 것이라 판단이 아니다. */
	private static final String INVALID_DAY_POLICY = "LAST_CALENDAR_DAY";

	/** 대사 전 상태. BE-016 이 매칭하면 그때 {@code MATCHED} 가 생긴다. */
	private static final String UNMATCHED = "UNMATCHED";

	public static TwinSnapshotResponse from(long businessId, TwinSnapshotService.Snapshot s) {
		List<RecurringFlow> recurring = s.recurringFlows().stream()
				.map(TwinSnapshotResponse::toRecurring)
				.toList();
		List<ExpectedFlow> expected = s.expectedFlows().stream()
				.map(TwinSnapshotResponse::toExpected)
				.toList();
		return new TwinSnapshotResponse(
				s.twinVersionId(), s.versionNo(), businessId, s.storeId(),
				s.asOf(), s.sourceSyncedAt(), s.confidenceLevel(), s.dataCoverageDays(),
				s.currentCashBalance(), s.debtBalance(), s.limitations(),
				recurring, expected,
				s.unclassifiedTransactionCount(), s.unmatchedSettlementCount(),
				new MonthToDate(s.monthToDate().monthStartBalance(),
						s.monthToDate().actualCashIn(), s.monthToDate().actualCashOut()));
	}

	private static RecurringFlow toRecurring(TwinSnapshotReader.RecurringFlow r) {
		// flowId 는 패턴의 공개 식별자다. 내부 PK 를 노출하지 않는다 (공통규약 §5).
		return new RecurringFlow(r.publicId(), r.direction(), r.category(), r.amount(),
				r.dayOfMonth(), r.effectiveFrom() == null ? null : r.effectiveFrom().toString(),
				null, INVALID_DAY_POLICY);
	}

	private static ExpectedFlow toExpected(TwinSnapshotReader.ExpectedFlow e) {
		// 예정 흐름에는 공개 식별자를 따로 두지 않았다. Twin 버전 안에서만 안정적이면 되므로
		// 원본 이벤트 식별자로 만든 접두 형태를 쓴다 — 내부 PK 를 그대로 노출하지 않는다.
		return new ExpectedFlow("flow_" + e.cashFlowEventId(), e.direction(), e.category(),
				e.amount(), e.expectedAt(), e.sourceType(), UNMATCHED);
	}
}
