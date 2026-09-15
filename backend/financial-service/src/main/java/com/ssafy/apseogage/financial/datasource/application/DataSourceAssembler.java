package com.ssafy.apseogage.financial.datasource.application;

import com.ssafy.apseogage.financial.datasource.domain.AdapterExposure;
import com.ssafy.apseogage.financial.datasource.domain.AnalysisReadiness;
import com.ssafy.apseogage.financial.datasource.domain.CollectionGap;
import com.ssafy.apseogage.financial.datasource.domain.ConnectionStatus;
import com.ssafy.apseogage.financial.datasource.domain.SourceDisplayName;
import com.ssafy.apseogage.financial.datasource.domain.SourceKind;
import com.ssafy.apseogage.financial.datasource.domain.SourceNaming;
import com.ssafy.apseogage.financial.datasource.infrastructure.DataSourceEntity;
import com.ssafy.apseogage.financial.datasource.infrastructure.DataSourceListLoader;
import com.ssafy.apseogage.financial.datasource.infrastructure.FinancialAccountEntity;
import com.ssafy.apseogage.financial.datasource.infrastructure.LoanAccountEntity;
import com.ssafy.apseogage.financial.datasource.infrastructure.SyncJobEntity;
import com.ssafy.apseogage.financial.integration.domain.ProviderCode;
import com.ssafy.apseogage.financial.sync.domain.CollectionRange;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * DB 행을 DS-01·DS-03 응답 모양으로 조립한다. <b>제공자를 호출하지 않는다</b> (OI-031).
 *
 * <p>여기 있는 값은 전부 이미 읽어 온 것이다. 실패도 {@code last_error_*} 에 저장된
 * 값이라, 소스 하나가 죽어서 전체가 {@code 500} 이 될 경로가 없다 — 그것이
 * "일부 소스가 실패해도 200" 계약을 규율이 아니라 구조로 지키는 방식이다.
 */
@Component
public class DataSourceAssembler {

	private static final Logger log = LoggerFactory.getLogger(DataSourceAssembler.class);

	/** 전 구간 KST (컬럼 TIMESTAMPTZ · PostgreSQL · JVM · 컨테이너가 일치). */
	static final ZoneId KST = ZoneId.of("Asia/Seoul");

	/**
	 * 최초 수집 상한 (연결 기준 §1). 달력 기준 3년이며 365×3 이 아니다.
	 *
	 * <p><b>정본은 {@link CollectionRange#MAX_MONTHS} 다.</b> 36개월은 <b>수집 정책</b>이고
	 * DS-01 은 그 결과를 표시할 뿐이다. 여기에 숫자를 따로 두면 수집이 쓰는 하한과
	 * DS-01 이 부족 기간을 재는 하한이 갈릴 수 있고, 그러면
	 * {@code collectionGaps[PROVIDER_LIMIT]} 가 실제로 요청하지 않은 구간을 부족 기간으로 그린다.
	 *
	 * <p>이름을 지우지 않고 별칭으로 남긴 이유는 이 클래스와 {@code DataSourceQueryService} 의
	 * 호출부를 건드리지 않기 위해서다 — BE-003 소유 코드의 변경분을 한 줄로 묶는다.
	 */
	static final int MAX_COLLECTION_MONTHS = CollectionRange.MAX_MONTHS;

	/** 오류 코드별 대체 경로 안내. 저장할 컬럼이 없어 코드에 둔다. */
	private static final Map<String, String> ERROR_HINTS = Map.of(
			"POS_UNAUTHORIZED", "재연결 또는 표준 파일 업로드로 진행할 수 있습니다.",
			"EXTERNAL_AUTH_FAILED", "다시 연결하면 수집을 이어갈 수 있습니다.",
			"EXTERNAL_PROVIDER_UNAVAILABLE", "잠시 후 다시 시도하거나 표준 파일 업로드로 진행할 수 있습니다.");

	private static final String DEFAULT_HINT = "연결 상태를 확인하고 다시 연결해 주세요.";

	/**
	 * 목록 조립 결과.
	 *
	 * @param excludedCount 계약이 표현할 수 없어 제외한 행 수 (OI-032)
	 */
	public record Assembled(List<DataSourceView> views, int excludedCount) {
	}

	/**
	 * 사업장의 모든 소스를 조립한다.
	 *
	 * @param baseDate 수집 기준일. 36개월 하한을 여기서 뺀다. <b>시계를 읽지 않고 받는다</b>
	 */
	public Assembled assemble(DataSourceListLoader.Rows rows, LocalDate baseDate) {
		LocalDate lowerBound = baseDate.minusMonths(MAX_COLLECTION_MONTHS);

		List<DataSourceView> views = new ArrayList<>();
		int excluded = 0;

		for (DataSourceEntity source : rows.sources()) {
			Optional<DataSourceView> view = assembleOne(source, rows, lowerBound);
			if (view.isPresent()) {
				views.add(view.get());
			}
			else {
				excluded++;
			}
		}
		return new Assembled(List.copyOf(views), excluded);
	}

	/**
	 * 한 소스. 계약이 표현할 수 없는 값이면 {@link Optional#empty()} 다 (OI-032).
	 *
	 * <p>예외를 던지지 않는다 — 행 하나가 DS-01 전체를 무너뜨리면 안 된다.
	 */
	public Optional<DataSourceView> assembleOne(DataSourceEntity source,
			DataSourceListLoader.Rows rows, LocalDate lowerBound) {

		Optional<SourceKind> kind = SourceKind.fromStorage(source.sourceType());
		Optional<ConnectionStatus> status = ConnectionStatus.fromStorage(source.connectionStatus());
		if (kind.isEmpty() || status.isEmpty()) {
			// 로그만으로는 부족하다 — analysisReadiness.missing 에도 드러낸다 (OI-032).
			log.warn("계약이 표현할 수 없는 소스라 목록에서 제외한다. publicId={} sourceType={} status={}",
					source.publicId(), source.sourceType(), source.connectionStatus());
			return Optional.empty();
		}

		Long id = source.dataSourceId();
		List<FinancialAccountEntity> accounts = rows.accountsBySource(id);
		List<LoanAccountEntity> loans = rows.loansBySource(id);

		AdapterExposure adapter = AdapterExposure.of(source.mock(), providerOf(source));
		FinancialAccountEntity account = accounts.isEmpty() ? null : accounts.get(0);
		LoanAccountEntity loan = loans.isEmpty() ? null : loans.get(0);

		LocalDate collectedFrom = toDate(source.collectionStartAt());
		LocalDate collectedTo = toDate(source.collectionEndAt());

		return Optional.of(new DataSourceView(
				source.publicId(),
				kind.get(),
				status.get(),
				adapter,
				// seedVersion 은 MOCK 일 때만 의미가 있다. REAL·FILE 에 값이 남아 있어도
				// 내리지 않는다 — 화면이 시연 데이터로 오인한다.
				adapter == AdapterExposure.MOCK ? source.seedVersion() : null,
				SourceDisplayName.of(kind.get(), namingOf(source, account, loan)).value(),
				account == null ? null : account.accountNumberMasked(),
				account == null ? null : account.currentBalance(),
				collectedFrom,
				collectedTo,
				gapsOf(lowerBound, collectedFrom, rows.failedJobsBySource(id)),
				rows.recordCountBySource(id),
				source.lastSuccessAt(),
				errorOf(source),
				List.of()));
	}

	/** DS-03 의 최근 이력. 계약 enum 밖 값은 조회 단계에서 걸러져 여기 오지 않는다. */
	public List<DataSourceView.SyncJobView> toSyncJobViews(List<SyncJobEntity> jobs) {
		return jobs.stream()
				.map(job -> new DataSourceView.SyncJobView(
						job.publicId(), job.jobType(), job.status(),
						job.processedCount(), job.completedAt()))
				.toList();
	}

	/**
	 * 분석 준비도.
	 *
	 * @param excludedCount 제외한 행 수. 0보다 크면 {@code missing} 에 항목이 생긴다 (OI-032)
	 */
	public AnalysisReadiness readinessOf(List<DataSourceView> views, int excludedCount) {
		boolean hasUsableAccount = views.stream()
				.filter(v -> v.type() == SourceKind.BANK_ACCOUNT)
				.anyMatch(v -> v.status() == ConnectionStatus.CONNECTED
						|| v.status() == ConnectionStatus.PARTIAL);

		long coveredMonths = views.stream()
				.filter(v -> v.type() == SourceKind.BANK_ACCOUNT)
				.mapToLong(DataSourceAssembler::coveredMonths)
				.max()
				.orElse(0);

		List<String> missing = new ArrayList<>(missingKindLabels(views));
		if (excludedCount > 0) {
			// 제외한 사실을 사용자 눈에 보이는 자리에 남긴다. 로그만 남기면
			// 소스가 사라진 것을 사용자는 보고 우리는 원인을 모른다 (OI-032).
			// 계약에 새 필드를 만들지 않고 기존 missing 배열을 쓴다.
			missing.add("표시할 수 없는 소스 %d건".formatted(excludedCount));
		}
		return AnalysisReadiness.evaluate(coveredMonths, hasUsableAccount, missing);
	}

	// ── 유도 ────────────────────────────────────────────────────

	private static List<String> missingKindLabels(List<DataSourceView> views) {
		EnumSet<SourceKind> connected = EnumSet.noneOf(SourceKind.class);
		for (DataSourceView view : views) {
			if (view.status() != ConnectionStatus.DISCONNECTED) {
				connected.add(view.type());
			}
		}
		// 계좌는 여기 넣지 않는다 — 계좌 부재는 ready=false 로 이미 말한다.
		return EnumSet.of(SourceKind.POS, SourceKind.CARD_SETTLEMENT, SourceKind.DELIVERY_SETTLEMENT)
				.stream()
				.filter(kind -> !connected.contains(kind))
				.map(kind -> kind.label() + " 자료")
				.toList();
	}

	private static long coveredMonths(DataSourceView view) {
		if (view.collectedFrom() == null || view.collectedTo() == null) {
			return 0;
		}
		return ChronoUnit.MONTHS.between(
				view.collectedFrom().withDayOfMonth(1), view.collectedTo().withDayOfMonth(1)) + 1;
	}

	private static List<CollectionGap> gapsOf(LocalDate lowerBound, LocalDate collectedFrom,
			List<SyncJobEntity> failedJobs) {

		List<CollectionGap> gaps = new ArrayList<>();

		CollectionGap providerLimit = CollectionGap.providerLimit(lowerBound, collectedFrom);
		if (providerLimit != null) {
			gaps.add(providerLimit);
		}
		for (SyncJobEntity job : failedJobs) {
			LocalDate from = toDate(job.rangeStartAt());
			LocalDate to = toDate(job.rangeEndAt());
			// 구간을 모르는 실패는 기간으로 표현할 수 없다. 임의로 채우지 않는다 (BR-045).
			if (from != null && to != null && !to.isBefore(from)) {
				gaps.add(CollectionGap.connectionFailed(from, to));
			}
		}
		return gaps;
	}

	private static DataSourceView.SourceError errorOf(DataSourceEntity source) {
		if (source.lastErrorCode() == null || source.lastErrorCode().isBlank()) {
			return null;
		}
		return new DataSourceView.SourceError(
				source.lastErrorCode(),
				source.lastErrorMessage(),
				ERROR_HINTS.getOrDefault(source.lastErrorCode(), DEFAULT_HINT));
	}

	private static SourceNaming namingOf(DataSourceEntity source,
			FinancialAccountEntity account, LoanAccountEntity loan) {

		return new SourceNaming(
				account == null ? null : account.accountAlias(),
				account == null ? null : account.bankName(),
				loan == null ? null : loan.productName(),
				source.externalMerchantName());
	}

	/** 모르는 provider 는 {@code null} 이다. 던지지 않는다 — DS-01 이 500 을 내면 안 된다. */
	private static ProviderCode providerOf(DataSourceEntity source) {
		if (source.provider() == null) {
			return null;
		}
		for (ProviderCode code : ProviderCode.values()) {
			if (code.name().equals(source.provider())) {
				return code;
			}
		}
		log.warn("모르는 provider 다. REAL 로 표시한다. publicId={} provider={}",
				source.publicId(), source.provider());
		return null;
	}

	private static LocalDate toDate(java.time.Instant instant) {
		return instant == null ? null : instant.atZone(KST).toLocalDate();
	}
}
