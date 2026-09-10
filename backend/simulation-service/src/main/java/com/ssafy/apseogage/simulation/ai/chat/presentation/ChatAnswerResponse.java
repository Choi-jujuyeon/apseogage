package com.ssafy.apseogage.simulation.ai.chat.presentation;

import com.ssafy.apseogage.simulation.ai.chat.domain.AnswerStatus;
import com.ssafy.apseogage.simulation.ai.chat.domain.ChatAnswer;
import com.ssafy.apseogage.simulation.ai.summary.domain.MetricUnit;
import java.math.BigDecimal;
import java.time.LocalDate;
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
	public record Metric(
			String code,
			String label,
			BigDecimal value,
			MetricUnit unit,
			Period period,
			List<String> sourceIds) {
	}

	public record Period(LocalDate from, LocalDate to) {
	}

	/**
	 * 근거 출처.
	 *
	 * <p>{@code navigation} 을 서버가 만들지 않는다. 화면 경로는 프런트 라우팅이고,
	 * 서버가 문자열로 만들면 라우팅을 바꿀 때마다 배포가 묶인다.
	 */
	public record Source(
			String sourceId,
			String type,
			String label,
			Reference reference) {
	}

	public record Reference(String resourceType, String referenceId, Long version) {
	}

	public record Basis(long twinVersion, Long scenarioVersion) {
	}

	/**
	 * 비치명 경고.
	 *
	 * <p>문구를 서버가 만들지 않는다 — 코드만 넘기고 표현은 화면이 정한다.
	 * 문구를 서버가 만들면 다국어·톤 변경 때마다 배포해야 한다.
	 */
	public record Warning(String code, String capabilityCode, boolean retryable) {
	}

	/** 도메인 결과를 계약 모양으로 옮긴다. */
	public static ChatAnswerResponse from(ChatAnswer answer, long elapsedMs) {
		// 지표가 어느 출처에서 왔는지는 단위가 아니라 종류로 판단한다.
		// 지금은 출처가 Tool 단위로 하나씩이므로 전체를 가리킨다 — 지표별 세분화는
		// 출처가 여러 개인 답변이 실제로 생길 때 계약과 함께 정한다.
		List<String> allSourceIds = answer.sources().stream()
				.map(com.ssafy.apseogage.simulation.ai.chat.domain.AnswerSource::sourceId)
				.toList();

		return new ChatAnswerResponse(
				answer.answer(),
				answer.status(),
				answer.metrics().stream()
						.map(m -> new Metric(m.code(), m.label(), m.value(), m.unit(),
								new Period(m.from(), m.to()), allSourceIds))
						.toList(),
				answer.sources().stream()
						.map(s -> new Source(s.sourceId(), s.type().name(), s.label(),
								new Reference(s.resourceType(), s.referenceId(), s.version())))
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
