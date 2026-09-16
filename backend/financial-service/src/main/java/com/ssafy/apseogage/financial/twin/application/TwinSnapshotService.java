package com.ssafy.apseogage.financial.twin.application;

import com.ssafy.apseogage.financial.common.error.BusinessException;
import com.ssafy.apseogage.financial.common.error.ErrorCode;
import com.ssafy.apseogage.financial.twin.infrastructure.DebtBalanceReader;
import com.ssafy.apseogage.financial.twin.infrastructure.TwinSnapshotReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.transaction.annotation.Transactional;

/**
 * FIN-I01 확정 Twin Snapshot 조립 (BE-018).
 *
 * <h2>{@code limitations} 가 이 계약의 안전장치다</h2>
 * FIN-I01 은 숫자만 넘긴다. 받는 쪽(Simulation)은 그 숫자가 무엇을 근거로 만들어졌는지
 * 알 방법이 없고, 우리 javadoc 도 그쪽에서는 보이지 않는다. <b>0 과 빈 배열이 "없다" 인지
 * "아직 못 만든다" 인지를 구분해 주는 것은 이 배열뿐이다.</b>
 *
 * <p>{@code debt_balance} 를 NULL 로 둔 것과 같은 함정이 반복되지 않게, 값이 비거나 0 인
 * 자리마다 사유를 한 줄씩 넣는다. 형식은 계약에 정의돼 있지 않다 —
 * {@code array<string>} 이라는 타입만 있고 문구 규칙이 없어 <b>임의로 정한다.</b>
 * 사람이 읽는 문장이며 기계 판정에 쓰지 않는다(그러라면 코드를 따로 뒀을 것이다).
 *
 * <h2>{@code monthlyBaseline} 을 내지 않는다</h2>
 * OQ-031 범위를 {@code monthly[].revenue} 12칸 + {@code monthToDate} 로 좁혔는데,
 * <b>12칸을 지금 데이터로 만들 수 없다.</b> 그 12칸은 기준월 포함 <b>앞으로의</b> 12개월이라
 * (FR-TWIN-007) 실적이 아니라 전망이다. 전망을 만드는 규칙(추세·계절성)은 FR-TWIN-012 이고
 * BE-020 업무다.
 *
 * <p>대안 둘이 다 막혀 있다. 0 으로 채우면 {@code debt_balance} 0 과 같은 함정이고,
 * {@code null} 요소를 넣으면 Simulation 의 {@code MonthlyGoals.of} 가
 * {@code Objects.requireNonNull(baselineRevenue.get(i))} 에서 터진다. 그쪽 javadoc 도
 * "없거나 12칸이 아니면 목표를 만들지 않는다 — 0원·추정으로 채우지 않는다" 라고 적는다.
 *
 * <p>그래서 <b>필드를 아예 내지 않고</b> 사유를 {@code limitations} 에 적는다. 그것이
 * Simulation 이 설계한 "없으면 목표를 만들지 않는다" 경로와 정확히 맞는다.
 * {@code monthToDate} 는 실적만으로 만들 수 있어 이번에 낸다 — 그쪽은 없으면 응답 자체를
 * 거부하는 필수 입력이다.
 */
@Service
public class TwinSnapshotService {

	static final String NO_EXPECTED_FLOWS =
			"정산 예정 흐름이 아직 만들어지지 않습니다 (BE-015 미반영). 빈 목록은 예정이 없다는 뜻이 아니라 아직 계산되지 않았다는 뜻입니다";

	/**
	 * 부채 소스가 연결되지 않아 근거가 없을 때만 붙는다 (BE-006).
	 *
	 * <p>연결돼 있고 부채가 0건이면 {@code debtBalance} 가 <b>0</b> 이고 이 줄은 붙지 않는다 —
	 * 그 0 은 "확인했고 없다" 라서 여기서 말하는 "모른다" 와 뜻이 다르다.
	 */
	static final String NO_DEBT =
			"부채 잔액을 제공하지 않습니다. 연결된 부채 소스가 없어 확인된 자료가 없다는 뜻이며 부채가 0원이라는 뜻이 아닙니다. 현금에서 상계하지 마십시오";

	static final String UNMATCHED_COUNT_NOT_MEANINGFUL =
			"미대사 정산 수 0은 대사가 끝났다는 뜻이 아니라 정산 예정 자료가 아직 없다는 뜻입니다 (BE-015 미반영)";

	static final String NO_MONTHLY_BASELINE =
			"월별 기본 예상 매출 12칸을 제공하지 않습니다 (BE-020 미착수). 확정 실적으로는 미래 12개월을 만들 수 없어 추정값을 넣지 않았습니다";

	static final String NO_RECURRING_FLOWS =
			"반복 현금흐름이 비어 있습니다. 상대방명 정규화 규칙이 없어 반복 후보가 만들어지지 않습니다 (OI-053)";

	static final String LOW_CONFIDENCE =
			"자료 보유 기간이 3개월 미만이라 확정값으로 쓰지 마십시오 (FR-TWIN-008)";

	/**
	 * 언제나 붙는다 (BE-006). 원금·이자 분리는 상환 방식별 상각 규칙이 계약에 없어 만들지 않았다.
	 *
	 * <p>{@code repayment_type} 이 enum 이 아닌 자유 문자열이고 반올림 규칙도 정해진 것이
	 * 없다 — Seed 골든의 {@code calculation-notes.md} 에 있는 식은 INF-003 의 모델이지 제품
	 * 규칙이 아니다. 12개월 전개는 {@code monthlyBaseline} 을 만드는 BE-020 이 같은 서비스
	 * 안에서 한다 (OQ-031 로 소유가 Financial 로 확정됐다).
	 */
	static final String NO_DEBT_SPLIT =
			"부채 상환의 원금·이자 분리를 제공하지 않습니다. 상환 방식별 상각 규칙이 계약에 없어 추정하지 않았습니다. 잔액·이율·월 상환액으로 직접 전개하십시오";

	/** V16 이전 버전. 합계는 있는데 근거 목록을 복구할 수 없다. */
	static final String NO_DEBT_SNAPSHOT =
			"이 Twin 버전에는 부채 구성 내역이 기록되지 않았습니다 (BE-006 이전 버전). 부채가 없다는 뜻이 아니며 합계는 debtBalance 를 보십시오";

	/** 부채 소스는 있는데 부채가 0건. 빈 배열이 "미제공" 으로 읽히지 않게 한다. */
	static final String EMPTY_DEBT_SCHEDULE =
			"연결된 부채 소스에 부채가 없습니다. 확인한 결과 0건이라는 뜻이며 자료가 없다는 뜻이 아닙니다";

	private final TwinSnapshotReader reader;
	private final ObjectMapper json;

	public TwinSnapshotService(TwinSnapshotReader reader, ObjectMapper json) {
		this.reader = reader;
		this.json = json;
	}

	/** FIN-I01 응답 한 벌. 필드명은 계약이 정한 것을 그대로 쓴다. */
	public record Snapshot(
			long twinVersionId,
			long versionNo,
			Long storeId,
			java.time.Instant asOf,
			java.time.Instant sourceSyncedAt,
			String confidenceLevel,
			Integer dataCoverageDays,
			long currentCashBalance,
			Long debtBalance,
			List<String> limitations,
			List<TwinSnapshotReader.RecurringFlow> recurringFlows,
			List<TwinSnapshotReader.ExpectedFlow> expectedFlows,
			int unclassifiedTransactionCount,
			int unmatchedSettlementCount,
			TwinSnapshotReader.MonthToDate monthToDate,
			List<DebtBalanceReader.LoanBalance> debtSchedule) {}

	/**
	 * @return 범위에 그 버전이 없으면 비어 있다. 상위가 404 로 낸다 —
	 *         403 은 그 버전이 존재한다는 사실을 알려준다 (NFR-007)
	 */
	@Transactional(readOnly = true)
	public Optional<Snapshot> find(long businessId, Long storeId, long versionNo) {
		return reader.findVersion(businessId, storeId, versionNo).map(header -> {
			if (!header.recurringSnapshotComplete()) {
				throw new BusinessException(ErrorCode.TWIN_NOT_READY,
						"해당 Twin 버전의 반복비 스냅샷이 없습니다. 새 버전을 생성해야 합니다");
			}
			var recurring = reader.recurringFlows(header.twinVersionId());
			for (var flow : recurring) {
				if (!"MONTHLY".equals(flow.frequency()) || flow.intervalValue() != 1
						|| flow.dayOfMonth() == null || flow.dayOfMonth() < 1 || flow.dayOfMonth() > 31
						|| flow.effectiveFrom() == null || flow.publicId() == null) {
					throw new BusinessException(ErrorCode.TWIN_NOT_READY,
							"반복비를 현재 월간 입력 계약으로 표현할 수 없습니다");
				}
			}
			var expected = reader.expectedFlows(header.twinVersionId());
			if (expected.stream().anyMatch(flow -> flow.sourceType() == null)) {
				throw new BusinessException(ErrorCode.TWIN_NOT_READY,
						"해당 Twin 버전의 예정 흐름 출처 복사본이 없습니다. 새 버전을 생성해야 합니다");
			}
			var mtd = reader.monthToDate(header.twinVersionId(), header.currentCashBalance(), header.asOf());
			List<DebtBalanceReader.LoanBalance> debtSchedule = debtScheduleOf(header);

			return new Snapshot(
					header.twinVersionId(), header.versionNo(), header.storeId(),
					header.asOf(), header.sourceSyncedAt(),
					header.confidenceLevel(), header.dataCoverageDays(),
					header.currentCashBalance(), header.debtBalance(),
					limitationsOf(header, recurring, expected, debtSchedule),
					recurring, expected,
					header.unclassifiedTransactionCount(), header.unmatchedSettlementCount(),
					mtd, debtSchedule);
		});
	}

	/**
	 * 비었거나 0 인 자리마다 사유를 한 줄씩. 빈 배열도 정상 응답이다 (계약: "없으면 빈 배열").
	 *
	 * <p>순서는 고정한다. 응답을 눈으로 비교할 때 줄 순서가 흔들리면 무엇이 바뀐 것인지
	 * 알기 어렵다.
	 */
	private static List<String> limitationsOf(TwinSnapshotReader.VersionHeader header,
			List<TwinSnapshotReader.RecurringFlow> recurring,
			List<TwinSnapshotReader.ExpectedFlow> expected,
			List<DebtBalanceReader.LoanBalance> debtSchedule) {
		List<String> out = new ArrayList<>();
		if (expected.isEmpty()) {
			out.add(NO_EXPECTED_FLOWS);
		}
		if (header.debtBalance() == null) {
			out.add(NO_DEBT);
		} else if (debtSchedule == null) {
			// 합계는 있는데 내역이 없다. 빈 배열로 내면 그 모순이 조용히 나간다.
			out.add(NO_DEBT_SNAPSHOT);
		} else {
			out.add(NO_DEBT_SPLIT);
			if (debtSchedule.isEmpty()) {
				out.add(EMPTY_DEBT_SCHEDULE);
			}
		}
		if (header.unmatchedSettlementCount() == 0) {
			// 0 이 "대사 완료" 로 읽히는 것을 막는다. debt_balance 를 NULL 로 둔 것과 같은 이유다.
			out.add(UNMATCHED_COUNT_NOT_MEANINGFUL);
		}
		// 지금은 언제나 붙는다. BE-020 이 전망을 만들면 그때 조건이 생긴다.
		out.add(NO_MONTHLY_BASELINE);
		if (recurring.isEmpty()) {
			out.add(NO_RECURRING_FLOWS);
		}
		if ("LOW".equals(header.confidenceLevel())) {
			out.add(LOW_CONFIDENCE);
		}
		return List.copyOf(out);
	}

	/**
	 * 버전에 고정된 부채 구성 내역 (BE-006 · V16).
	 *
	 * <h2>{@code loan_account} 를 다시 읽지 않는다</h2>
	 * 과거 버전을 조회했는데 부채만 오늘 값이 나오면 안 된다 (FR-TWIN-004). BE-019 가
	 * {@code financial_twin_cash_flow.source_type} 에 "과거 조회에서 현재 원본을 참조하지
	 * 않음" 을 못박은 것과 같은 원칙이다.
	 *
	 * <h2>V16 이전 버전은 {@code null} 이다 — 빈 배열이 아니다</h2>
	 * 빈 배열로 내면 {@code debtBalance} 가 있는데 내역이 0건인 모순이 조용히 나간다.
	 * {@code null} 이면 서비스 전역 {@code non_null} 설정이 키 자체를 빼므로 받는 쪽이 값을
	 * 쓸 수 없고, 사유는 {@link #NO_DEBT_SNAPSHOT} 이 말한다.
	 *
	 * <p><b>{@code 409 TWIN_NOT_READY} 를 쓰지 않는다.</b> BE-019 는 V13 이전 반복비에 그것을
	 * 썼는데, 그쪽은 {@code recurringFlows} 가 <b>빈 배열</b>로 나가 "반복비가 없는 사업장" 과
	 * 구분되지 않는 것이 문제였다. 여기는 키를 내지 않아 그 혼동이 없고, 나머지 필드는 전부
	 * 정상이라 버전 전체를 거부할 근거가 없다.
	 */
	private List<DebtBalanceReader.LoanBalance> debtScheduleOf(
			TwinSnapshotReader.VersionHeader header) {

		if (header.debtSnapshot() == null) {
			return null;
		}
		return json.readValue(header.debtSnapshot(),
				new TypeReference<List<DebtBalanceReader.LoanBalance>>() {});
	}
}
