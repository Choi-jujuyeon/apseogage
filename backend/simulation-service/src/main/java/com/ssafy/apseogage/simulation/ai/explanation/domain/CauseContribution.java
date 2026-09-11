package com.ssafy.apseogage.simulation.ai.explanation.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * 결과가 이렇게 나온 원인 하나 ({@code AI-06} 의 {@code why[]}).
 *
 * <p><b>Engine 이 계산한 값이다.</b> AI 가 만들지 않는다 — 원인 귀속은 숫자 판정이고
 * 그건 Backend 몫이다 (`CLAUDE.md` §7, {@code FR-AI-010}).
 *
 * <p><b>지금은 항상 비어 있다.</b> 출처인 {@code simulation_result.cause_contributions}
 * 에 쓰는 코드가 없다 — 생산자는 {@code BE-025}(원인 기여도 계산)이고 착수 전이다.
 * 이 타입과 읽는 자리를 미리 두는 이유는, {@code BE-025} 가 들어왔을 때 코드를 다시
 * 손대지 않기 위해서다. 판단 근거는 {@code OQ-032}.
 *
 * @param cardPublicId 원인이 된 카드. <b>가정에서 온 원인이면 {@code null}</b> 이며
 *                     그 자체가 의미다 ("겨울 매출 감소 가정" 처럼 카드가 없는 원인)
 * @param label        원인 명칭. 화면에 그대로 나간다
 * @param impactAmount 영향 금액 (원 단위 정수). 음수는 현금이 줄었다는 뜻이다
 * @param share        기여 비율 {@code 0.0 ~ 1.0}. 상호작용을 여러 카드에 중복
 *                     귀속하지 않으므로 합이 1.0 이 아닐 수 있다 ({@code FR-SIM-012})
 */
public record CauseContribution(
		String cardPublicId,
		String label,
		long impactAmount,
		BigDecimal share) {

	public CauseContribution {
		Objects.requireNonNull(label, "label");
		Objects.requireNonNull(share, "share");
	}
}
