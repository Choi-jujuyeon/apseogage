package com.ssafy.apseogage.simulation.card.presentation;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * CARD-08 요청 본문 (docs/api-spec/endpoints/card.md [CARD-08] §1, BE-044).
 *
 * @param inputVersion 편집 세션의 로컬 입력 버전. 서버는 해석하지 않고 응답에 그대로 돌려준다 —
 *     프론트가 자기 최신 값과 다른 응답을 버려 늦게 도착한 과거 응답이 최신 그래프를 덮지 않게
 *     한다 (OQ-046 ③). <b>응답이 이 값을 돌려주도록 계약이 규정하므로 필수다.</b>
 * @param scenarioVersion 이 요청이 딛고 선 시나리오 버전. 실제 계산 버전과 다르면
 *     {@code previewStatus=STALE} 이다. 없으면 대조하지 않는다({@code READY})
 * @param twinVersion 기준 Twin 버전. 없으면 최신 확정 Twin 을 쓴다
 */
public record ScenarioPreviewRequest(
		@Schema(description = "편집 세션의 입력 버전. 응답에 그대로 돌아온다", example = "7")
		@NotNull @PositiveOrZero Long inputVersion,

		@Schema(description = "요청이 딛고 선 시나리오 버전. 다르면 previewStatus=STALE", example = "6")
		@Positive Long scenarioVersion,

		@Schema(description = "기준 Twin 버전. 미지정 시 최신 확정 Twin", example = "18")
		@Positive Long twinVersion) {
}
