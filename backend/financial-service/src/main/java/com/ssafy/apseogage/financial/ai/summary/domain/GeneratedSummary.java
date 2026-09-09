package com.ssafy.apseogage.financial.ai.summary.domain;

import java.util.List;
import java.util.Objects;

/**
 * AI 가 만든 요약 초안. <b>아직 검증되지 않았다.</b>
 *
 * <p>이 타입이 {@code SummaryStatus} 를 갖지 않는 것은 의도다 — AI 가 스스로 자기
 * 응답을 "검증됨"으로 표시할 수 없어야 한다. 판정은 {@code SummaryVerifier} 가 한다.
 *
 * <p>{@code limitations} 는 AI 가 쓴 해석 한계 문구다. 숫자를 포함하면 그 숫자도
 * 검증 대상이다 — 한계 문구에 슬쩍 들어간 숫자가 검증을 비켜가면 안 된다.
 *
 * @param headline    한 줄 요약
 * @param body        상황 설명 문단
 * @param limitations 해석 한계 문구
 */
public record GeneratedSummary(String headline, List<String> body, List<String> limitations) {

	public GeneratedSummary {
		body = List.copyOf(Objects.requireNonNullElse(body, List.of()));
		limitations = List.copyOf(Objects.requireNonNullElse(limitations, List.of()));
	}

	/**
	 * 생성이 사실상 실패했는지.
	 *
	 * <p>예외 없이 빈 문장이 돌아오는 경우가 있다 — LLM 이 안전 필터로 응답을 비우거나,
	 * 구조화 출력이 빈 문자열로 채워질 때다. 이걸 통과시키면 빈 요약이 {@code VERIFIED} 로
	 * 나간다.
	 */
	public boolean isBlank() {
		return (headline == null || headline.isBlank()) && body.stream().allMatch(s -> s == null || s.isBlank());
	}

	/** 검증 대상 문장 전체. 한계 문구까지 포함한다. */
	public List<String> allSentences() {
		return java.util.stream.Stream.of(
						headline == null ? java.util.stream.Stream.<String>empty() : java.util.stream.Stream.of(headline),
						body.stream(),
						limitations.stream())
				.flatMap(s -> s)
				.filter(s -> s != null && !s.isBlank())
				.toList();
	}
}
