package com.ssafy.apseogage.financial.datasource.application;

import com.ssafy.apseogage.financial.common.error.BusinessException;
import com.ssafy.apseogage.financial.common.error.ErrorCode;
import com.ssafy.apseogage.financial.datasource.domain.AdapterExposure;
import com.ssafy.apseogage.financial.datasource.domain.SourceKind;
import com.ssafy.apseogage.financial.datasource.infrastructure.DataSourceEntity;
import com.ssafy.apseogage.financial.datasource.infrastructure.DataSourceRepository;
import com.ssafy.apseogage.financial.datasource.infrastructure.FinancialAccountEntity;
import com.ssafy.apseogage.financial.datasource.infrastructure.FinancialAccountRepository;
import com.ssafy.apseogage.financial.integration.domain.ProviderCode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * DS-04 데이터 소스 재연결.
 *
 * <h2>유형·provider·외부 자원을 유지하고 자격 증명만 교체한다</h2>
 * <b>과거 거래와 수집 이력을 초기화하지 않는다</b> (FR-DATA-016).
 * {@code collection_start_at}·{@code collection_end_at}·{@code last_success_at}·
 * {@code source_record} 를 건드리지 않는다 — 초기화하면 이미 수집한 구간을 다시 받아야 하고,
 * 그 사이 제공자가 이력을 줄이면 영영 복구할 수 없다.
 *
 * <h2>이 클래스는 트랜잭션을 열지 않는다</h2>
 * 멱등 키 처리(Redis)만 하고, 판정과 쓰기는 {@link DataSourceReconnector} 가 트랜잭션
 * 안에서 한다. 이유는 {@link DataSourceConnectService} 와 같다 — Redis 는 트랜잭션에
 * 참여하지 않으므로 키 처리가 안에 있으면 롤백돼도 키가 살아남는다.
 */
@Service
public class DataSourceReconnectService {

	/** 멱등 키 네임스페이스. DS-02 와 섞이지 않게 한다. */
	static final String OPERATION = "ds-reconnect";

	private final DataSourceRepository dataSources;
	private final FinancialAccountRepository accounts;
	private final DataSourceReconnector reconnector;
	private final IdempotencyGuard idempotency;

	public DataSourceReconnectService(DataSourceRepository dataSources,
			FinancialAccountRepository accounts, DataSourceReconnector reconnector,
			IdempotencyGuard idempotency) {

		this.dataSources = dataSources;
		this.accounts = accounts;
		this.reconnector = reconnector;
		this.idempotency = idempotency;
	}

	public ReconnectResult reconnect(ReconnectCommand command) {
		Optional<String> existing =
				idempotency.reserve(command.businessId(), OPERATION, command.idempotencyKey());
		if (existing.isPresent()) {
			return reread(command.businessId(), existing.get());
		}

		try {
			ReconnectResult result = reconnector.reconnect(command);
			idempotency.complete(command.businessId(), OPERATION, command.idempotencyKey(),
					result.dataSourceId());
			return result;
		}
		catch (RuntimeException e) {
			idempotency.release(command.businessId(), OPERATION, command.idempotencyKey());
			throw e;
		}
	}

	private ReconnectResult reread(long businessId, String dataSourceId) {
		DataSourceEntity source = dataSources.findByBusinessIdAndPublicId(businessId, dataSourceId)
				.orElseThrow(() -> new BusinessException(ErrorCode.DATA_SOURCE_NOT_FOUND));

		return new ReconnectResult(source.publicId(),
				SourceKind.fromStorage(source.sourceType()).orElseThrow(),
				AdapterExposure.of(source.mock(), providerOf(source)),
				accountNumberMaskedOf(businessId, source.dataSourceId()),
				source.connectedAt());
	}

	/** 멱등 재요청에도 마스킹 계좌번호를 실어 준다. 응답 모양이 최초 요청과 같아야 한다. */
	private String accountNumberMaskedOf(long businessId, Long dataSourceId) {
		List<FinancialAccountEntity> rows =
				accounts.findAllByBusinessIdAndDataSourceId(businessId, dataSourceId);
		return rows.isEmpty() ? null : rows.get(0).accountNumberMasked();
	}

	private static ProviderCode providerOf(DataSourceEntity source) {
		return DataSourceReconnector.providerCodeOf(source.provider());
	}

	/**
	 * DS-04 요청.
	 *
	 * @param adapterMode 생략이면 {@code null} — 기존 값을 쓴다
	 * @param exchangedExternalLoanId 인가 코드 교환 결과. 대출 REAL 경로만
	 */
	public record ReconnectCommand(
			long businessId,
			long userId,
			String dataSourceId,
			String ownershipVerificationId,
			boolean hasAuthorizationCode,
			AdapterExposure adapterMode,
			String exchangedExternalLoanId,
			String idempotencyKey) {
	}

	/** DS-04 응답. {@code nextAction} 은 언제나 {@code START_INCREMENTAL_SYNC} 라 담지 않는다. */
	public record ReconnectResult(
			String dataSourceId,
			SourceKind type,
			AdapterExposure adapterMode,
			String accountNumberMasked,
			Instant reconnectedAt) {
	}
}
