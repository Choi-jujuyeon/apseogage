package com.ssafy.apseogage.financial.datasource.application;

import com.ssafy.apseogage.financial.common.api.PublicId;
import com.ssafy.apseogage.financial.common.error.BusinessException;
import com.ssafy.apseogage.financial.common.error.ErrorCode;
import com.ssafy.apseogage.financial.datasource.domain.AdapterExposure;
import com.ssafy.apseogage.financial.datasource.domain.SourceKind;
import com.ssafy.apseogage.financial.datasource.infrastructure.DataSourceEntity;
import com.ssafy.apseogage.financial.datasource.infrastructure.DataSourceRepository;
import com.ssafy.apseogage.financial.integration.domain.ProviderCode;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * DS-02 데이터 소스 연결.
 *
 * <h2>Initial Sync 를 시작하지 않는다</h2>
 * 이 API 는 <b>데이터 소스만</b> 만든다. 수집은 사용자가 연결 결과를 확인한 뒤
 * {@code SYNC-01} 로 따로 시작한다. 그래서 {@code sync_job} 에 아무것도 쓰지 않고,
 * 응답의 {@code nextAction} 이 언제나 {@code START_INITIAL_SYNC} 다.
 *
 * <h2>이 클래스는 트랜잭션을 열지 않는다</h2>
 * 멱등 키 처리(Redis)만 하고, 실제 쓰기는 {@link DataSourceCreator} 가 트랜잭션 안에서
 * 한다. Redis 는 트랜잭션에 참여하지 않으므로 키 처리를 트랜잭션 안에 두면
 * 롤백돼도 키가 살아남는다 — 실패한 요청의 키가 TTL 까지 남아 재시도를 막는다.
 */
@Service
public class DataSourceConnectService {

	/** 멱등 키 네임스페이스. DS-04 와 섞이지 않게 한다. */
	static final String OPERATION = "ds-connect";

	private final DataSourceRepository dataSources;
	private final DataSourceCreator creator;
	private final IdempotencyGuard idempotency;

	public DataSourceConnectService(DataSourceRepository dataSources, DataSourceCreator creator,
			IdempotencyGuard idempotency) {

		this.dataSources = dataSources;
		this.creator = creator;
		this.idempotency = idempotency;
	}

	/**
	 * 소스를 연결한다.
	 *
	 * <p>트랜잭션 밖에서 멱등 키를 먼저 잡는다. 안에서 잡으면 롤백될 때 Redis 키는
	 * 남아 — Redis 는 트랜잭션에 참여하지 않는다 — 실패한 요청의 키가 살아남는다.
	 */
	public ConnectResult connect(ConnectCommand command) {
		Optional<String> existing =
				idempotency.reserve(command.businessId(), OPERATION, command.idempotencyKey());
		if (existing.isPresent()) {
			// 같은 키의 완료된 요청. 새 자원을 만들지 않고 기존 것을 돌려준다.
			return reread(command.businessId(), existing.get());
		}

		try {
			ConnectResult result = creator.create(command);
			idempotency.complete(command.businessId(), OPERATION, command.idempotencyKey(),
					result.dataSourceId());
			return result;
		}
		catch (RuntimeException e) {
			// 실패한 요청의 키를 풀어 준다. 안 풀면 사용자가 원인을 고치고 다시 눌러도
			// TTL 이 끝날 때까지 409 만 돌아온다.
			idempotency.release(command.businessId(), OPERATION, command.idempotencyKey());
			throw e;
		}
	}

	/** 멱등 재요청. 상태 값만 조회 시점의 실제 상태다. */
	private ConnectResult reread(long businessId, String dataSourceId) {
		DataSourceEntity source = dataSources.findByBusinessIdAndPublicId(businessId, dataSourceId)
				.orElseThrow(() -> new BusinessException(ErrorCode.DATA_SOURCE_NOT_FOUND));

		return new ConnectResult(source.publicId(),
				SourceKind.fromStorage(source.sourceType()).orElseThrow(),
				AdapterExposure.of(source.mock(), providerOf(source)),
				null,
				source.connectedAt());
	}

	private static ProviderCode providerOf(DataSourceEntity source) {
		for (ProviderCode code : ProviderCode.values()) {
			if (code.name().equals(source.provider())) {
				return code;
			}
		}
		return null;
	}

	/**
	 * DS-02 요청.
	 *
	 * @param userId 소유 확인의 신청자와 같아야 한다
	 * @param seedVersion {@code MOCK} 일 때만 의미가 있다
	 */
	public record ConnectCommand(
			long businessId,
			long userId,
			Long storeId,
			SourceKind kind,
			AdapterExposure adapterMode,
			ProviderCode provider,
			String ownershipVerificationId,
			boolean hasAuthorizationCode,
			String seedVersion,
			String idempotencyKey) {
	}

	/** DS-02 응답. {@code nextAction} 은 언제나 {@code START_INITIAL_SYNC} 라 담지 않는다. */
	public record ConnectResult(
			String dataSourceId,
			SourceKind type,
			AdapterExposure adapterMode,
			String accountNumberMasked,
			Instant createdAt) {
	}
}
