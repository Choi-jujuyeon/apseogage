package com.ssafy.apseogage.simulation.card.presentation;

import com.ssafy.apseogage.simulation.card.application.CardStorageService.Snapshot;
import com.ssafy.apseogage.simulation.card.domain.CardSnapshot;
import java.util.List;
import java.util.Map;

/**
 * CARD-07 응답 (docs/api-spec/endpoints/card.md [CARD-07]).
 *
 * <p>저장된 일정만 돌려준다 — 이 API 는 계산하지 않으므로 {@code goalEvaluation} 같은
 * Engine 산출물을 담지 않는다. 미완성 입력은 {@code missingFields} 로 그대로 노출한다
 * (숫자를 만들어 채우지 않는다).
 */
public record TimelineApprovalResponse(long scenarioVersion, List<Card> cards,
		Map<String, List<String>> missingFields) {

	public record Card(String cardId, String scheduleMode, List<String> executionMonths,
			List<String> allowedMonths, Integer runDurationMonths, boolean locked, String status) {}

	public static TimelineApprovalResponse from(Snapshot snapshot) {
		return new TimelineApprovalResponse(
				snapshot.scenarioVersion(),
				snapshot.cards().stream().map(TimelineApprovalResponse::card).toList(),
				snapshot.missingFields());
	}

	private static Card card(CardSnapshot card) {
		return new Card(card.cardId(), card.scheduleMode(),
				card.executionMonths().stream().map(m -> m.month().toString()).toList(),
				card.allowedMonths().stream().map(m -> m.month().toString()).toList(),
				card.runDurationMonths(), card.locked(), card.status());
	}
}
