package com.ssafy.apseogage.financial.transaction.application;

import com.ssafy.apseogage.financial.common.api.PublicId;
import com.ssafy.apseogage.financial.transaction.domain.CashFlowNormalizer;
import com.ssafy.apseogage.financial.transaction.domain.NormalizedCashFlow;
import com.ssafy.apseogage.financial.transaction.domain.SourceRecordRef;
import com.ssafy.apseogage.financial.transaction.infrastructure.CashFlowEventRepository;
import com.ssafy.apseogage.financial.transaction.infrastructure.SourceRecordStatusRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * 원본 1건 → {@code cash_flow_event} 1행 + {@code record_status} 전이 (FR-NORM-001).
 *
 * <p>소스가 무엇이든 이 자리를 지난다. 새 소스를 붙이는 사람은
 * {@link CashFlowNormalizer} 를 구현해 이 메서드에 넘기면 되고, 여기에 분기를 더할 일은
 * 없다.
 *
 * <h2>한 트랜잭션이다</h2>
 * 이벤트 적재와 원본 상태 전이가 같이 커밋된다. 나뉘면 "이벤트는 있는데 원본은 아직
 * {@code RECEIVED}" 또는 그 반대가 생기고, 둘 다 다음 실행이 무엇을 해야 하는지 말해주지
 * 못한다.
 *
 * <h2>실패해도 던지지 않는다</h2>
 * 한 건의 변환 실패로 수집 배치가 죽지 않는다. {@link CashFlowWriteResult#FAILED} 를
 * 돌려주고 부르는 쪽이 센다. 대신 <b>어느 원본이 실패했는지</b>를 로그에 남긴다 —
 * 실패 행은 {@code RECEIVED} 로 남아 다음에도 같은 자리에서 다시 실패하므로, 건수만
 * 세면 "매번 같은 행" 인지 "매번 다른 행" 인지 구분할 수 없다.
 *
 * <p>DB 오류는 잡지 않는다. 그건 이 건의 문제가 아니라 연결·스키마의 문제이고, 삼키면
 * 전부 실패하면서도 배치가 성공으로 끝난다.
 */
@Component
public class CashFlowEventWriter {

	private static final Logger log = LoggerFactory.getLogger(CashFlowEventWriter.class);

	private final CashFlowEventRepository events;
	private final SourceRecordStatusRepository records;
	private final ObjectMapper objectMapper;
	private final Clock clock;

	public CashFlowEventWriter(
			CashFlowEventRepository events,
			SourceRecordStatusRepository records,
			ObjectMapper objectMapper, Clock clock) {
		this.events = events;
		this.records = records;
		this.objectMapper = objectMapper;
		this.clock = clock;
	}

	/**
	 * 원본 1건을 공통 이벤트로 옮긴다.
	 *
	 * @param normalizer 그 소스의 변환 규칙
	 * @param ref        원본 행. {@code recordType} 이 변환기가 맡는 종류와 같아야 한다
	 * @param payload    그 소스의 적재 값
	 */
	@Transactional
	public <P> CashFlowWriteResult write(CashFlowNormalizer<P> normalizer, SourceRecordRef ref, P payload) {
		if (records.lockMatchingSource(ref.businessId(), ref.sourceRecordId(), ref.recordType().name())
				.isEmpty()) {
			log.warn("원본 참조가 일치하지 않는다 sourceRecordId={} businessId={} recordType={}",
					ref.sourceRecordId(), ref.businessId(), ref.recordType());
			return CashFlowWriteResult.FAILED;
		}

		NormalizedCashFlow event;
		try {
			event = normalizer.normalize(ref, payload);
		}
		catch (IllegalArgumentException rejected) {
			// 어느 원본인지 남긴다. 건수만 세면 같은 행이 매번 실패하는 것을 알 수 없다.
			log.warn("원본을 변환하지 못했다 sourceRecordId={} businessId={} recordType={} 이유={}",
					ref.sourceRecordId(), ref.businessId(), ref.recordType(), rejected.getMessage());
			return CashFlowWriteResult.FAILED;
		}

		String metadata;
		try {
			metadata = serialize(event.eventMetadata());
		}
		catch (JacksonException broken) {
			// 부가 정보를 조용히 버리지 않는다. 버리면 잔액 대사(PoC 5번)가 근거를 잃는다.
			log.warn("event_metadata 를 직렬화하지 못했다 sourceRecordId={} 이유={}",
					ref.sourceRecordId(), broken.getMessage());
			return CashFlowWriteResult.FAILED;
		}

		Instant now = clock.instant();
		int inserted = events.insertIfAbsent(
				event.businessId(),
				event.sourceRecordId(),
				event.eventType().name(),
				event.direction().name(),
				event.amount(),
				event.flowStatus().name(),
				event.occurredAt(),
				event.expectedAt(),
				event.category().name(),
				event.description(),
				event.sourceType().name(),
				event.affectsCashBalance(),
				event.excluded(),
				event.oneTime(),
				event.counterpartyName(),
				event.counterpartyNameNormalized(),
				event.classificationSource().name(),
				event.classificationConfidence(),
				metadata,
				event.userConfirmed(),
				event.reviewStatus().name(),
				event.storeId(),
				PublicId.generate(PublicId.Prefix.CASH_FLOW_EVENT).value(),
				now);

		// 0 이어도 전이는 시도한다. 이벤트는 있는데 원본이 RECEIVED 로 남아 있던 행
		// (이전 실행이 전이 직전에 죽은 경우)이 여기서 정리된다. 이미 NORMALIZED 면 0 건이고
		// 그것도 정상이다.
		records.markNormalized(ref.businessId(), ref.sourceRecordId(), now);

		return inserted == 1 ? CashFlowWriteResult.CREATED : CashFlowWriteResult.ALREADY_PRESENT;
	}

	/** 빈 지도는 컬럼을 {@code NULL} 로 둔다 — {@code {}} 를 넣으면 "부가 정보가 있다" 로 읽힌다. */
	private String serialize(Map<String, Object> metadata) {
		if (metadata == null || metadata.isEmpty()) {
			return null;
		}
		return objectMapper.writeValueAsString(metadata);
	}
}
