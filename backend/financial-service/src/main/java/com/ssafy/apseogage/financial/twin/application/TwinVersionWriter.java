package com.ssafy.apseogage.financial.twin.application;

import com.ssafy.apseogage.financial.common.api.PublicId;
import com.ssafy.apseogage.financial.datasource.domain.ConfidenceLevel;
import com.ssafy.apseogage.financial.twin.domain.TwinScope;
import com.ssafy.apseogage.financial.twin.infrastructure.CashBalanceReader;
import com.ssafy.apseogage.financial.twin.infrastructure.TwinCoverageReader;
import com.ssafy.apseogage.financial.twin.infrastructure.TwinRepository;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Twin 버전 하나를 만든다 (BE-018 · FR-TWIN-001·002·003).
 *
 * <h2>한 트랜잭션이다</h2>
 * Twin 행 확보 · 버전 INSERT · 현금흐름 스냅샷 복사가 같이 커밋된다. 나뉘면 흐름이 없는
 * 빈 버전이 남고, 읽는 쪽은 그것을 "현금흐름이 0건인 사업장" 으로 읽는다.
 *
 * <h2>스케줄러를 두지 않는다</h2>
 * BE-013·015 의 스윕과 다르다. 저쪽은 원본이 쌓이면 만드는 것이라 주기가 곧 트리거지만,
 * Twin 은 "데이터가 의미 있게 바뀌었을 때" 만드는 것이다. 30초마다 만들면 하루 2,880개가
 * 쌓이고 {@code version_no} 가 의미를 잃는다.
 *
 * <p>{@code generation_reason} 이 {@code INITIAL_SYNC / INCREMENTAL_SYNC / RECONCILIATION /
 * USER_CORRECTION / ASSUMPTION_CHANGE} 다섯인 것이 그 증거다 — 사건이 계기다.
 * 무엇이 사건인지 판정하는 것(기획서 §72 {@code material_change_triggers})은 <b>BE-019</b>
 * 범위라 여기서는 명시적 진입점만 둔다. 부르면 만들고, 언제 부를지는 BE-019 가 정한다.
 *
 * <h2>지어내지 않는 값</h2>
 * <ul>
 *   <li>{@code debt_balance} — {@code loan_account} 에 적재하는 코드가 서비스 전체에 없다
 *       (BE-006 미착수). NULL 로 둔다. 0 은 "부채가 없다" 로 읽혀 BR-031 의 취지와 반대다</li>
 *   <li>{@code unmatched_settlement_count} — {@code settlement_expectation} 을 세지만
 *       그 테이블을 채우는 코드는 BE-015 다. 머지 전까지 0 이고, 그 0 은 "대사가 끝났다"
 *       가 아니라 "아직 예정이 없다" 는 뜻이다</li>
 * </ul>
 */
@Service
public class TwinVersionWriter {

	private static final Logger log = LoggerFactory.getLogger(TwinVersionWriter.class);

	/** FR-TWIN-008 — 3개월 미만은 확정 표현을 쓸 수 없다. */
	private static final int MEDIUM_MIN_DAYS = 90;

	/** 12개월 이상이어야 연간 비교·전망의 근거가 된다. */
	private static final int HIGH_MIN_DAYS = 365;

	private final TwinRepository twins;
	private final CashBalanceReader cash;
	private final TwinCoverageReader coverage;
	private final Clock clock;

	public TwinVersionWriter(TwinRepository twins, CashBalanceReader cash,
			TwinCoverageReader coverage, Clock clock) {
		this.twins = twins;
		this.cash = cash;
		this.coverage = coverage;
		this.clock = clock;
	}

	/** 만들어진 버전. 부르는 쪽이 번호와 내부 PK 를 모두 알아야 한다 (OQ-014). */
	public record CreatedVersion(long twinVersionId, long versionNo, long currentCashBalance,
			int cashFlowCount, ConfidenceLevel confidenceLevel) {}

	/**
	 * 지금 시점의 Twin 버전을 만든다.
	 *
	 * @param reason {@code financial_twin_version.generation_reason} 허용값 하나
	 */
	@Transactional(isolation = Isolation.REPEATABLE_READ)
	public CreatedVersion create(TwinScope scope, String reason) {
		Instant now = clock.instant();
		long twinId = twins.ensureTwin(scope, now);
		long versionNo = twins.nextVersionNo(twinId);

		CashBalanceReader.CashBalance balance = cash.read(scope);
		TwinCoverageReader.Coverage cov = coverage.read(scope);

		ConfidenceLevel confidence = confidenceOf(cov.coverageDays());

		long twinVersionId = twins.insertVersion(new TwinRepository.NewTwinVersion(
				twinId, versionNo, now,
				cov.dataStart(), cov.dataEnd(),
				balance.total(),
				// 부채는 근거가 없다. 위 javadoc 참고.
				null,
				confidence.name(),
				cov.coverageDays(),
				reason,
				cov.sourceSyncedAt(),
				cov.unclassifiedCount(),
				cov.unmatchedSettlementCount(),
				PublicId.generate(PublicId.Prefix.SNAPSHOT).value()));

		int copied = twins.copyCashFlows(twinVersionId, scope, now);
		twins.copyRecurringPatterns(twinVersionId, scope, now);
		twins.markRecurringSnapshotComplete(twinVersionId);

		log.info("Twin 버전 생성 businessId={} storeId={} versionNo={} 현금={} 흐름={} 신뢰={}",
				scope.businessId(), scope.storeId(), versionNo, balance.total(), copied, confidence);

		if (balance.hasNoAccount()) {
			// 잔액 0 과 계좌 없음은 다르다. 후자는 현금을 아직 알 수 없다는 뜻이다.
			log.warn("소유 확인된 계좌가 없어 현금 잔액을 0 으로 기록했다 businessId={} versionNo={}",
					scope.businessId(), versionNo);
		}
		return new CreatedVersion(twinVersionId, versionNo, balance.total(), copied, confidence);
	}

	/**
	 * 보유 일수 → 신뢰 수준.
	 *
	 * <p>경계값은 {@link ConfidenceLevel} javadoc 이 정해 둔 것을 그대로 쓴다 —
	 * 12개월 이상 {@code HIGH}, 3~11개월 {@code MEDIUM}, 3개월 미만 {@code LOW}.
	 * 같은 값 집합을 두 곳에서 다르게 판정하면 연결 화면과 Twin 이 어긋난다.
	 */
	private static ConfidenceLevel confidenceOf(Integer coverageDays) {
		int days = coverageDays == null ? 0 : coverageDays;
		if (days >= HIGH_MIN_DAYS) {
			return ConfidenceLevel.HIGH;
		}
		return days >= MEDIUM_MIN_DAYS ? ConfidenceLevel.MEDIUM : ConfidenceLevel.LOW;
	}
}
