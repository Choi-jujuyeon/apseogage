package com.ssafy.apseogage.simulation.card.presentation;

import com.ssafy.apseogage.simulation.card.domain.CardPreset;
import java.util.List;

/**
 * CARD-01 기본 카드 프리셋 목록 ({@code card.md} [CARD-01] §2).
 *
 * <p>공개 필드명은 계약을 따르고 값은 {@link CardPreset} 의 정의 레코드를 그대로 내보낸다 —
 * {@code directInputSchema ← directInputDefinition}, {@code effectSchemas ← effectDefinitions},
 * {@code scheduleSchema ← scheduleConstraints}. 계약 표에 없는 {@code guidance}·{@code reviewReasons} 는
 * 내보내지 않는다. {@code industries} 는 "2026-09-10 제안, 미승인"이고 카탈로그에 없어 내보내지 않는다.
 */
public record CardPresetResponse(List<Item> content, Page page) {

	public record Item(
			String presetId,
			String title,
			String icon,
			CardPreset.Category category,
			CardPreset.Kind kind,
			CardPreset.InputDefinition directInputSchema,
			List<CardPreset.InputDefinition> effectSchemas,
			CardPreset.ScheduleConstraints scheduleSchema,
			List<String> relatedPresetIds,
			List<String> conflictPresetIds) {

		static Item from(CardPreset p) {
			return new Item(p.presetId(), p.title(), p.icon(), p.category(), p.kind(),
					p.directInputDefinition(), p.effectDefinitions(), p.scheduleConstraints(),
					p.relatedPresetIds(), p.conflictPresetIds());
		}
	}

	public record Page(int number, int size, int totalElements, int totalPages) {}

	static CardPresetResponse of(List<CardPreset> all, int page, int size) {
		int from = Math.min(page * size, all.size());
		int to = Math.min(from + size, all.size());
		int totalPages = all.isEmpty() ? 0 : (all.size() + size - 1) / size;
		return new CardPresetResponse(
				all.subList(from, to).stream().map(Item::from).toList(),
				new Page(page, size, all.size(), totalPages));
	}
}
