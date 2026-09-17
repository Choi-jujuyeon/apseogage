package com.ssafy.apseogage.simulation.ai.chat.presentation;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ssafy.apseogage.simulation.ai.chat.domain.AnswerStatus;
import com.ssafy.apseogage.simulation.ai.chat.domain.ChatAnswer;
import com.ssafy.apseogage.simulation.ai.summary.domain.MetricUnit;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * {@code AI-11} 응답 본문.
 *
 * <p>도메인 타입을 그대로 직렬화하지 않는다. 도메인은 조립에 편한 모양이고 응답은
 * 계약이 정한 모양이다 — 도메인을 고칠 때 프런트가 같이 깨지면 안 된다.
 *
 * <p>{@code answer} 는 {@link AnswerStatus#VERIFIED} 일 때만 채워진다.
 * {@code metrics}·{@code sources}·{@code basis} 는 <b>어떤 상태에서도</b> 채워진다 —
 * 수치·출처 이동은 AI 장애와 무관하게 동작해야 한다 ({@code FR-AI-013}).
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record ChatAnswerResponse(
		String answer,
		AnswerStatus answerStatus,
		List<Metric> metrics,
		List<Source> sources,
		Basis basis,
		List<Warning> warnings,
		List<String> limitations,
		List<String> followUpQuestions,
		String notice,
		long elapsedMs) {

	/**
	 * 답변이 인용한 확정 수치.
	 *
	 * <p>프런트는 이 값·단위만 렌더링하고 <b>본문에서 숫자를 다시 파싱하지 않는다.</b>
	 * 그래야 표시값과 검증된 값이 같다.
	 */
	@JsonInclude(JsonInclude.Include.ALWAYS)
	public record Metric(
			String code,
			String label,
			BigDecimal value,
			MetricUnit unit,
			Period period,
			List<String> sourceIds,
			/**
			 * 답변 문장이 이 지표를 실제로 인용했는지 ({@code S15P21A308-454}).
			 *
			 * <p>조회한 것을 모두 그리면 무엇이 답이고 무엇이 곁다리인지 알 수 없다.
			 * 화면은 인용된 것을 먼저 보이고 나머지를 접는다. 답변이 폐기되면
			 * 전부 {@code false} 다 — 인용한 문장이 없기 때문이다.
			 */
			boolean cited) {
	}

	@JsonInclude(JsonInclude.Include.ALWAYS)
	public record Period(LocalDate from, LocalDate to) {
	}

	/**
	 * 근거 출처.
	 *
	 * <p><b>내부 근거의 {@code navigation} 은 서버가 만들지 않는다.</b> 화면 경로는
	 * 프런트 라우팅이고, 서버가 문자열로 만들면 라우팅을 바꿀 때마다 배포가 묶인다 —
	 * 프런트가 {@code reference} 로 만든다.
	 *
	 * <p><b>{@code EXTERNAL} 만 예외다.</b> 계약이 "{@code navigation.href} 는 Backend 가
	 * 생성한 허용된 내부 경로 또는 외부 제공기관 URL 만 반환하며 LLM 이 임의 URL 을
	 * 만들지 못하게 한다" 고 못박는다. 외부 링크는 프런트가 조립할 근거가 없고, 조립하게
	 * 두면 결국 LLM 이 준 문자열을 쓰게 된다.
	 *
	 * <p>{@code provider} 이하는 {@code EXTERNAL} 일 때만 채워진다. 내부 근거에서는
	 * {@code null} 이고 {@code spring.jackson.default-property-inclusion=non_null} 이
	 * 응답에서 지운다 — 기존 응답 모양이 바뀌지 않는다.
	 */
	@JsonInclude(JsonInclude.Include.ALWAYS)
	public record Source(
			String sourceId,
			String type,
			String label,
			Reference reference,
			String provider,
			String dataset,
			Region region,
			Period period,
			OffsetDateTime updatedAt,
			OffsetDateTime retrievedAt,
			String freshness,
			Navigation navigation) {
	}

	@JsonInclude(JsonInclude.Include.ALWAYS)
	public record Reference(String resourceType, String referenceId, Long version) {
	}

	/** 외부 자료의 기준 지역 ({@code BR-045}). */
	@JsonInclude(JsonInclude.Include.ALWAYS)
	public record Region(String code, String name) {
	}

	/** 원본으로 이동하는 링크. {@code kind} 는 {@code IN_APP} 또는 {@code EXTERNAL} 이다. */
	@JsonInclude(JsonInclude.Include.ALWAYS)
	public record Navigation(String kind, String href, String label) {
	}

	@JsonInclude(JsonInclude.Include.ALWAYS)
	public record Basis(long twinVersion, Long scenarioVersion) {
	}

	/**
	 * 비치명 경고.
	 *
	 * <p>문구를 서버가 만들지 않는다 — 코드만 넘기고 표현은 화면이 정한다.
	 * 문구를 서버가 만들면 다국어·톤 변경 때마다 배포해야 한다.
	 */
	@JsonInclude(JsonInclude.Include.ALWAYS)
	public record Warning(String code, String capabilityCode, boolean retryable) {
	}

	/**
	 * 근거 하나를 계약 모양으로 옮긴다.
	 *
	 * <p>외부 근거는 {@code reference} 가 {@code null} 이고 증적이 채워진다.
	 * 내부 근거는 그 반대다 — 둘을 한 응답에서 섞어도 프런트가 {@code type} 으로 구분한다
	 * ({@code FR-AI-018}).
	 */
	private static Source source(com.ssafy.apseogage.simulation.ai.chat.domain.AnswerSource s) {
		var ext = s.external();
		if (ext == null) {
			return new Source(s.sourceId(), s.type().name(), s.label(),
					new Reference(s.resourceType(), s.referenceId(), s.version()),
					null, null, null, null, null, null, null, null);
		}
		return new Source(s.sourceId(), s.type().name(), s.label(),
				null,
				ext.provider(), ext.dataset(),
				new Region(ext.regionCode(), ext.regionName()),
				new Period(ext.periodFrom(), ext.periodTo()),
				ext.updatedAt(), ext.retrievedAt(), ext.freshness(),
				new Navigation("EXTERNAL", ext.navigationHref(), ext.dataset()));
	}

	/** 도메인 결과를 계약 모양으로 옮긴다. */
	public static ChatAnswerResponse from(ChatAnswer answer, long elapsedMs) {
		// 지표마다 실제로 온 출처만 가리킨다 (S15P21A308-454).
		//
		// 예전에는 전체를 가리켰다. 출처가 Tool 단위로 하나뿐이던 시절의 근사였는데,
		// 이제 한 답변에 STORE·PLAN·EXTERNAL 이 함께 나오면서 "현재 현금 잔액 ·
		// 내 가게 금융 데이터 · 계획 계산 결과" 처럼 틀린 출처가 붙었다.
		// FR-AI-018 은 각 근거가 어디서 왔는지 구분할 수 있어야 한다고 요구한다.
		//
		// 귀속을 모르는 지표는 전체를 가리킨다 — 틀린 하나를 고르는 것보다 낫다.
		List<String> allSourceIds = answer.sources().stream()
				.map(com.ssafy.apseogage.simulation.ai.chat.domain.AnswerSource::sourceId)
				.toList();

		return new ChatAnswerResponse(
				answer.answer(),
				answer.status(),
				answer.metrics().stream()
						.map(m -> new Metric(m.code(), m.label(), m.value(), m.unit(),
								new Period(m.from(), m.to()),
								answer.metricSources().getOrDefault(m.code(), allSourceIds),
								answer.citedMetricCodes().contains(m.code())))
						.toList(),
				answer.sources().stream()
						.map(ChatAnswerResponse::source)
						.toList(),
				new Basis(answer.basis().twinVersion(), answer.basis().scenarioVersion()),
				answer.warnings().stream()
						.map(w -> new Warning(w.code().name(),
								w.capability() == null ? null : w.capability().name(),
								w.retryable()))
						.toList(),
				answer.limitations(),
				answer.followUpQuestions(),
				answer.notice(),
				elapsedMs);
	}
}
