package com.ssafy.apseogage.simulation.ai.chat.domain;

import com.ssafy.apseogage.simulation.ai.summary.domain.SummaryMetric;
import java.util.List;
import java.util.Objects;

/**
 * 챗봇 문장 생성에서 외부 LLM 에 전달하는 유일한 입력 ({@code NFR-034}, {@code FR-AI-019}).
 *
 * <p><b>여기에 담을 수 없는 것은 LLM 에 갈 수 없다.</b> 원문 거래·계좌번호·거래 상대방
 * 실명을 담을 필드를 두지 않는다 — 마스킹을 잊는 실수를 코드로 막는다.
 *
 * <p><b>{@code SafeContext} 를 재사용하지 않는 이유.</b> 그 타입은 {@code month} 를
 * 필수로 요구한다. 챗봇 답변은 월 단위가 아니다 — "지난 3개월 재료비 추이"는 어느 한
 * 달이 아니다. 그 타입은 두 서비스에 복제돼 정합 검사가 바이트 일치를 요구하므로,
 * 챗봇 때문에 느슨하게 만들면 {@code month} 없는 진단 요약이 컴파일된다 (Spec 설계 3).
 *
 * <p><b>{@code history} 가 없는 것은 의도다.</b> 이전 턴의 숫자가 문장에 재인용되면 그
 * 숫자는 이번 요청의 {@code metrics} 에 없어서 답변 전체가 폐기된다. 맥락은 "무엇을
 * 조회할지"를 정할 때만 필요하므로 {@code AI-I01} 에만 넘긴다 (Spec 설계 8).
 *
 * @param question   사용자 질문 원문
 * @param metrics    인용 가능한 확정 수치. <b>이 밖의 숫자를 쓰면 폐기된다</b>
 * @param sources    근거 종류 (`STORE` / `PLAN` / `EXTERNAL`)
 * @param mismatched 재생성 요청일 때 앞선 시도에서 어긋난 지표 코드. <b>값은 담지 않는다</b>
 */
public record ChatSafeContext(
		String question,
		List<SummaryMetric> metrics,
		List<String> sources,
		List<String> mismatched,
		boolean retry) {

	public ChatSafeContext(String question, List<SummaryMetric> metrics,
			List<String> sources, List<String> mismatched) {
		this(question, metrics, sources, mismatched,
				mismatched != null && !mismatched.isEmpty());
	}

	public ChatSafeContext {
		Objects.requireNonNull(question, "question");
		metrics = List.copyOf(Objects.requireNonNull(metrics, "metrics"));
		sources = List.copyOf(Objects.requireNonNullElse(sources, List.of()));
		mismatched = List.copyOf(Objects.requireNonNullElse(mismatched, List.of()));
	}

	/** 첫 시도. */
	public static ChatSafeContext of(
			String question, List<SummaryMetric> metrics, List<String> sources) {
		return new ChatSafeContext(question, metrics, sources, List.of());
	}

	/**
	 * 재생성 시도.
	 *
	 * <p>어긋난 <b>지표 코드만</b> 알려 준다. 값을 보내면 모델이 그 값을 문장에 그대로
	 * 박아 통과시키므로, 검증이 "AI 가 맞는지"가 아니라 "AI 가 지시를 따랐는지"를 보는
	 * 것이 된다 (Spec 설계 6).
	 */
	public ChatSafeContext retryWith(List<String> mismatchedCodes) {
		return new ChatSafeContext(question, metrics, sources, mismatchedCodes, true);
	}

	public boolean isRetry() {
		return retry;
	}
}
