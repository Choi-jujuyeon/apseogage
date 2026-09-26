package com.ssafy.apseogage.simulation.ai.whatif.application;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 직전 답변의 계획 바구니와 이번 가정 계산 호출을 합친다 (Spec 2026-09-27-chat-plan-basket 보완).
 *
 * <p>서버는 대화를 기억하지 않는다. 플래너가 앞 대화를 읽어 바구니를 다시 만들어야 하는데,
 * "월 30만원" 처럼 계획 이름이 없는 답에는 계획 하나만 넘겨 앞 계획이 빠졌다(2026-09-27 운영 리허설).
 * 그래서 화면이 직전 {@code collect.items} 를 {@code plan} 으로 되돌려 보내고, 여기서 결정적으로 합친다.
 *
 * <ul>
 *   <li>이번 계획이 바구니의 한 계획과 같으면(프리셋 또는 이름) — 그 계획만 이번 값으로 갱신, 나머지는 유지.</li>
 *   <li>바구니에 없는 계획이고 사장님이 "같이·추가·함께" 라고 했으면 — 바구니에 더한다.</li>
 *   <li>그 밖에는 이번 계획 하나만(새로 시작).</li>
 * </ul>
 *
 * <p>합친 값도 원소마다 다시 사장님 말로 거른다({@link WhatIfDraftGuard}) — 바구니는 클라이언트가 보낸 값이다.
 */
final class WhatIfBasket {

	private static final Pattern ADD_WORDS = Pattern.compile("같이|함께|추가|더해|더하|포함|도\\s*(넣|해|하)");

	private WhatIfBasket() {
	}

	/** 합친 원소 목록. 늘 하나 이상이다. */
	static List<Map<String, String>> merge(Map<String, String> current, List<Map<String, String>> basket,
			String question) {
		Map<String, String> single = new LinkedHashMap<>(current);
		single.remove(WhatIfToolSpec.ITEMS);
		if (basket == null || basket.isEmpty()) {
			return List.of(single);
		}
		int match = indexOf(single, basket);
		if (match >= 0) {
			if (basket.size() < 2) {
				return List.of(single);
			}
			List<Map<String, String>> merged = new ArrayList<>(basket);
			Map<String, String> updated = new LinkedHashMap<>(basket.get(match));
			single.forEach((name, value) -> {
				if (value != null && !value.isBlank()) updated.put(name, value);
			});
			merged.set(match, updated);
			return List.copyOf(merged);
		}
		if (question != null && ADD_WORDS.matcher(question).find() && hasWhat(single)) {
			List<Map<String, String>> merged = new ArrayList<>(basket);
			merged.add(single);
			return List.copyOf(merged);
		}
		return List.of(single);
	}

	/** 같은 계획 — 프리셋이 같거나, 프리셋이 없으면 이름이 같다. */
	private static int indexOf(Map<String, String> single, List<Map<String, String>> basket) {
		String preset = single.get("presetId");
		String title = single.get("title");
		for (int i = 0; i < basket.size(); i++) {
			Map<String, String> item = basket.get(i);
			if (preset != null && Objects.equals(preset, item.get("presetId"))) return i;
		}
		for (int i = 0; i < basket.size(); i++) {
			Map<String, String> item = basket.get(i);
			if (title != null && Objects.equals(title, item.get("title"))) return i;
		}
		return -1;
	}

	private static boolean hasWhat(Map<String, String> single) {
		return single.get("presetId") != null || single.get("title") != null;
	}
}
