package com.ssafy.apseogage.financial.datasource.application;

import com.ssafy.apseogage.financial.common.error.BusinessException;
import com.ssafy.apseogage.financial.common.error.ErrorCode;
import com.ssafy.apseogage.financial.datasource.domain.AnalysisReadiness;
import com.ssafy.apseogage.financial.datasource.infrastructure.DataSourceEntity;
import com.ssafy.apseogage.financial.datasource.infrastructure.DataSourceListLoader;
import com.ssafy.apseogage.financial.datasource.infrastructure.DataSourceRepository;
import com.ssafy.apseogage.financial.datasource.infrastructure.FinancialAccountEntity;
import com.ssafy.apseogage.financial.datasource.infrastructure.FinancialAccountRepository;
import com.ssafy.apseogage.financial.datasource.infrastructure.LoanAccountRepository;
import com.ssafy.apseogage.financial.datasource.infrastructure.SyncJobRepository;
import com.ssafy.apseogage.financial.integration.domain.FinancialAccountPort;
import com.ssafy.apseogage.financial.integration.domain.IntegrationException;
import com.ssafy.apseogage.financial.integration.domain.NormalizedAccount;
import com.ssafy.apseogage.financial.integration.domain.ProviderCode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * DS-01 목록 · DS-03 상세 · DS-06 연결 가능 계좌.
 *
 * <h2>DS-01·DS-03 은 제공자를 호출하지 않는다 (OI-031)</h2>
 * 응답 전부가 DB 에서 나온다. 그래서 소스 하나가 죽어도 전체가 {@code 500} 이 될 경로가
 * 없다 — "일부 소스가 실패해도 200" 을 구조로 보장한다.
 *
 * <p><b>여기에 실시간 조회를 추가하지 마라.</b> "잔액을 최신으로" 라는 이유로
 * {@code fetchAccounts} 를 넣는 순간 소스 하나의 타임아웃이 사업장 전체 조회를 무너뜨린다.
 * 최신값이 필요하면 {@code SYNC-01} 로 수집하고 DB 를 갱신한다.
 *
 * <p>외부를 부르는 것은 <b>DS-06 하나뿐</b>이고, 거기만 {@code 502} 를 낸다.
 */
@Service
public class DataSourceQueryService {

	/** DS-03 이 노출하는 Job 유형. 계약 enum 밖 값을 응답에 싣지 않는다. */
	private static final Set<String> EXPOSED_JOB_TYPES = Set.of("INITIAL_SYNC", "INCREMENTAL_SYNC");

	/** DS-03 이 노출하는 Job 상태. {@code QUEUED}·{@code CANCELLED} 는 계약에 없다. */
	private static final Set<String> EXPOSED_JOB_STATUSES = Set.of("SUCCEEDED", "FAILED", "RUNNING");

	private static final Limit RECENT_JOB_LIMIT = Limit.of(5);

	private final DataSourceListLoader loader;
	private final DataSourceAssembler assembler;
	private final DataSourceRepository dataSources;
	private final FinancialAccountRepository accounts;
	private final LoanAccountRepository loans;
	private final SyncJobRepository syncJobs;
	private final List<FinancialAccountPort> financialPorts;
	private final ProviderCredentialResolver credentials;
	private final Clock clock;

	public DataSourceQueryService(DataSourceListLoader loader, DataSourceAssembler assembler,
			DataSourceRepository dataSources, FinancialAccountRepository accounts,
			LoanAccountRepository loans, SyncJobRepository syncJobs,
			List<FinancialAccountPort> financialPorts, ProviderCredentialResolver credentials,
			Clock clock) {

		this.loader = loader;
		this.assembler = assembler;
		this.dataSources = dataSources;
		this.accounts = accounts;
		this.loans = loans;
		this.syncJobs = syncJobs;
		this.financialPorts = financialPorts;
		this.credentials = credentials;
		this.clock = clock;
	}

	// ── DS-01 ───────────────────────────────────────────────────

	/**
	 * 데이터 소스 목록.
	 *
	 * <p>소스가 0건이어도 {@code 404} 가 아니다 — 정상 신규 사업장이다.
	 * "사업장이 없다" 는 Gateway 가 판정한다 (Financial 은 {@code core.business} 를 읽지 않는다).
	 */
	@Transactional(readOnly = true)
	public DataSourceListView list(long businessId) {
		DataSourceListLoader.Rows rows = loader.load(businessId);
		DataSourceAssembler.Assembled assembled = assembler.assemble(rows, today());
		AnalysisReadiness readiness =
				assembler.readinessOf(assembled.views(), assembled.excludedCount());

		return new DataSourceListView(assembled.views(), readiness);
	}

	// ── DS-03 ───────────────────────────────────────────────────

	/** 소스 상세 + 최근 동기화 이력 5건. */
	@Transactional(readOnly = true)
	public DataSourceView detail(long businessId, String dataSourceId) {
		DataSourceEntity source = dataSources
				.findByBusinessIdAndPublicId(businessId, dataSourceId)
				.orElseThrow(DataSourceQueryService::notFound);

		Long id = source.dataSourceId();
		DataSourceListLoader.Rows rows = new DataSourceListLoader.Rows(
				List.of(source),
				Map.of(id, accounts.findAllByBusinessIdAndDataSourceId(businessId, id)),
				Map.of(id, loans.findAllByBusinessIdAndDataSourceId(businessId, id)),
				Map.of(),
				Map.of(id, dataSources.countRecordsByBusinessId(businessId).stream()
						.filter(row -> id.equals(row.getDataSourceId()))
						.mapToLong(DataSourceRepository.SourceRecordCount::getRecordCount)
						.sum()));

		DataSourceView view = assembler
				.assembleOne(source, rows, today().minusMonths(DataSourceAssembler.MAX_COLLECTION_MONTHS))
				// 계약이 표현할 수 없는 행은 존재를 드러내지 않는다 (OI-032).
				.orElseThrow(DataSourceQueryService::notFound);

		return view.withRecentSyncJobs(assembler.toSyncJobViews(
				syncJobs.findAllByBusinessIdAndDataSourceIdAndJobTypeInAndStatusInOrderByRequestedAtDesc(
						businessId, id, EXPOSED_JOB_TYPES, EXPOSED_JOB_STATUSES, RECENT_JOB_LIMIT)));
	}

	// ── DS-06 ───────────────────────────────────────────────────

	/**
	 * 제공자에서 조회 가능한 계좌 목록. <b>여기만 외부를 호출한다.</b>
	 *
	 * @throws BusinessException {@code 400} 미지원 provider · {@code 502} 제공자 장애
	 */
	@Transactional(readOnly = true)
	public List<ConnectableAccountView> connectableAccounts(long businessId, ProviderCode provider) {
		FinancialAccountPort port = portFor(provider);

		List<NormalizedAccount> fetched;
		try {
			fetched = port.fetchAccounts(businessId, credentials.resolve(businessId, provider));
		}
		catch (IntegrationException e) {
			throw IntegrationExceptionTranslator.translate(e);
		}

		// 이미 연결된 계좌를 표시한다. 사용자가 같은 계좌를 또 고르면 DS-02 가 409 를 낸다.
		Set<String> connected = accounts.findAllByBusinessId(businessId).stream()
				.map(FinancialAccountEntity::externalAccountId)
				.filter(java.util.Objects::nonNull)
				.collect(Collectors.toSet());

		return fetched.stream()
				.map(account -> new ConnectableAccountView(
						account.account().externalAccountId(),
						account.bankName(),
						// 마스킹 값만 내린다. AccountRef 의 원문은 응답에 닿지 않는다 (NFR-006).
						account.account().accountNumberMasked(),
						account.accountType(),
						account.currentBalance(),
						connected.contains(account.account().externalAccountId())))
				.toList();
	}

	/**
	 * provider 에 맞는 Adapter 를 고른다.
	 *
	 * <p>{@code ADAPTER_FINANCIAL} 배선으로 real 또는 mock 빈 <b>하나만</b> 올라온다
	 * (INF-001). 새 스위치를 만들지 않고 그 빈이 대표하는 provider 와 요청을 대조한다.
	 * 어긋나면 {@code 400} 이다 — 지금 이 환경이 붙을 수 없는 provider 를 요청한 것이다.
	 */
	private FinancialAccountPort portFor(ProviderCode provider) {
		return financialPorts.stream()
				.filter(port -> port.provider() == provider)
				.findFirst()
				.orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR,
						"지원하지 않는 제공자입니다."));
	}

	private LocalDate today() {
		return LocalDate.now(clock.withZone(DataSourceAssembler.KST));
	}

	/** 없는 자원과 타 사업장 자원을 구분하지 않는다 (규약 §2). */
	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.DATA_SOURCE_NOT_FOUND);
	}
}
