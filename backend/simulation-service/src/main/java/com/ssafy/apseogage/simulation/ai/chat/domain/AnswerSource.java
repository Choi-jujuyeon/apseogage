package com.ssafy.apseogage.simulation.ai.chat.domain;

import com.ssafy.apseogage.simulation.ai.toolgateway.domain.SourceType;
import java.util.Objects;

/**
 * 답변 근거 하나 ({@code AI-11} 응답의 {@code sources[]}).
 *
 * <p><b>내부 PK 를 담지 않는다.</b> {@code reference} 는 {@code public_id} 또는 버전
 * 번호다 (API 공통규약 §5) — 이 값이 사용자 화면의 "원본 보기"로 흘러간다.
 *
 * <p>{@code navigation} 의 링크를 서버가 만들지 않는다. 화면 경로는 프런트 라우팅이고,
 * 서버가 문자열로 만들면 라우팅을 바꿀 때마다 배포가 묶인다. 프런트가
 * {@code resourceType} + {@code referenceId} 로 만든다.
 *
 * @param sourceId     응답 안에서만 유효한 출처 ID. {@code metrics[].sourceIds} 가 이걸 가리킨다
 * @param type         근거 종류
 * @param label        화면 표시 이름
 * @param resourceType 원본 자원 종류 (`FINANCIAL_TWIN` / `SIMULATION_RESULT` / `SCENARIO`)
 * @param referenceId  원본 식별자. 공개 ID 또는 버전 번호. 외부 자료면 {@code null}
 * @param version      원본 버전. 없으면 {@code null}
 */
public record AnswerSource(
		String sourceId,
		SourceType type,
		String label,
		String resourceType,
		String referenceId,
		Long version) {

	public AnswerSource {
		Objects.requireNonNull(sourceId, "sourceId");
		Objects.requireNonNull(type, "type");
	}

	/** 내 가게 금융 근거. Twin 버전이 식별자다. */
	public static AnswerSource store(String sourceId, long twinVersion) {
		return new AnswerSource(sourceId, SourceType.STORE, "내 가게 금융 데이터",
				"FINANCIAL_TWIN", null, twinVersion);
	}

	/**
	 * 계산 결과 근거. 프런트는 결과 화면으로 보낸다.
	 */
	public static AnswerSource plan(
			String sourceId, String label, String publicId, Long scenarioVersion) {
		return new AnswerSource(sourceId, SourceType.PLAN,
				label == null ? "저장 계획" : label,
				"SIMULATION_RESULT", publicId, scenarioVersion);
	}

	/**
	 * 계획 자체가 근거일 때. 프런트는 <b>계획 화면</b>으로 보낸다.
	 *
	 * <p>{@link #plan} 과 나눠 두는 이유: 둘 다 {@code SourceType.PLAN} 이지만
	 * {@code resourceType} 이 다르다. 하나로 묶어 {@code SIMULATION_RESULT} 로 고정하면,
	 * "겨울 확장 계획 기준입니다" 라는 근거를 눌렀을 때 존재하지 않는 결과 화면으로 간다.
	 */
	public static AnswerSource scenario(
			String sourceId, String label, String publicId, Long scenarioVersion) {
		return new AnswerSource(sourceId, SourceType.PLAN,
				label == null ? "저장 계획" : label,
				"SCENARIO", publicId, scenarioVersion);
	}
}
