package com.ssafy.apseogage.financial.transaction.presentation;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ssafy.apseogage.financial.common.api.PageResponse;
import com.ssafy.apseogage.financial.integration.domain.MaskingRules;
import com.ssafy.apseogage.financial.transaction.application.TransactionListService;
import com.ssafy.apseogage.financial.transaction.infrastructure.TransactionListReader;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record TransactionListResponse(List<Row> content, PageResponse.PageInfo page, Summary summary) {
	/**
	 * {@code description} 은 <b>마스킹하지 않는다</b> — 2026-09-21 사용자 결정.
	 *
	 * <p>계좌 거래 242건 중 121건이 {@code counterparty_name} 과 {@code memo} 가 모두 비어 있어
	 * 화면이 "거래처 정보 없음" 만 띄웠다. 정작 적요에는 242건 전부 값이 있다
	 * ({@code 대출원금 상환} · {@code 공과금 자동이체} 등). 사용자가 금액이 무엇인지 알 수 없어
	 * <b>직접 분류하는 것조차 불가능</b>했다 (FR-NORM-013).
	 *
	 * <p>{@link MaskingRules#personName} 을 적요에 씌우면 첫 글자만 남아
	 * {@code 대출원금 상환} 이 {@code 대○○○○○○○} 가 된다 — 문제가 그대로 남는다.
	 *
	 * <p><b>남는 위험.</b> 적요는 제공자가 준 값이라 실계좌에서는 입금자 이름이 그대로 올 수 있다.
	 * 현재 연결 대상이 SSAFY 교육용 금융망이라 실제 개인 계좌가 아니어서 노출 위험이 없다고 보고
	 * 그대로 내보낸다. <b>실서비스 계좌를 붙이기 전에 이 결정을 다시 검토한다</b> (NFR-027).
	 */
	@JsonInclude(JsonInclude.Include.ALWAYS)
	public record Row(String eventId, String eventType, String direction, long amount, String status,
			OffsetDateTime occurredAt, OffsetDateTime expectedAt, String category, String counterparty,
			String memo, String description, String sourceType, String sourceId, String recurringPatternId, BigDecimal confidence,
			String classificationSource, boolean needsReview, boolean excluded, Long twinVersion, boolean oneTime) { }
	public record Summary(long totalIn, long totalOut, long unclassifiedCount) { }

	public static TransactionListResponse from(TransactionListService.Result result, int page, int size) {
		long total = result.summary().totalCount();
		return new TransactionListResponse(result.content().stream().map(TransactionListResponse::row).toList(),
				PageResponse.of(List.of(), page, size, total).page(),
				new Summary(result.summary().totalIn(), result.summary().totalOut(), result.summary().unclassifiedCount()));
	}

	private static Row row(TransactionListReader.Row value) {
		return new Row(value.eventId(), value.eventType(), value.direction(), value.amount(), value.status(),
				value.occurredAt(), value.expectedAt(), value.category() == null ? "UNKNOWN" : value.category(), MaskingRules.personName(value.counterparty()),
				value.memo(), value.description(), value.sourceType(), value.sourceId(), value.recurringPatternId(), value.confidence(),
				classificationSource(value.classificationSource()), value.needsReview(), value.excluded(), value.twinVersion(), value.oneTime());
	}

	private static String classificationSource(String stored) {
		return switch (stored) {
			case "USER", "USER_INPUT" -> "USER_INPUT";
			case "RULE", "MERCHANT_RULE" -> "MERCHANT_RULE";
			case "AI", "AI_INTERPRETED" -> "AI_INTERPRETED";
			case "UNCLASSIFIED" -> "UNCLASSIFIED";
			default -> "FINANCIAL_DATA";
		};
	}
}
