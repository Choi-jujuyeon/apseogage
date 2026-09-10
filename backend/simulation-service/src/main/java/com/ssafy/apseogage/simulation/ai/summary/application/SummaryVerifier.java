package com.ssafy.apseogage.simulation.ai.summary.application;

import com.ssafy.apseogage.simulation.ai.summary.domain.ExtractedDate;
import com.ssafy.apseogage.simulation.ai.summary.domain.ExtractedFigure;
import com.ssafy.apseogage.simulation.ai.summary.domain.GeneratedSummary;
import com.ssafy.apseogage.simulation.ai.summary.domain.MetricUnit;
import com.ssafy.apseogage.simulation.ai.summary.domain.SummaryMetric;
import com.ssafy.apseogage.simulation.ai.summary.domain.SummaryTimepoint;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * AI 문장의 숫자를 확정 수치와 대조한다 (FR-AI-010).
 *
 * <p><b>이 클래스가 이 작업의 존재 이유다.</b> 금융 서비스에서 AI 가 틀린 숫자를 말하는
 * 것은 아무 말도 하지 않는 것보다 나쁘다. 사용자는 요약을 읽고 판단을 내린다.
 *
 * <p>판정은 전부 아니면 전무다. 틀린 숫자만 고쳐 끼우지 않는다 — 나머지 문장이 그 숫자를
 * 전제로 쓰였다는 사실을 무시하게 된다. "매출은 3,240만원으로 7월보다 6.1% 늘었습니다"
 * 에서 매출만 고치면 {@code 6.1%} 가 근거 없는 값이 된다 (Spec 설계 1).
 */
@Component
public class SummaryVerifier {

	private final FigureExtractor extractor;

	public SummaryVerifier(FigureExtractor extractor) {
		this.extractor = extractor;
	}

	/**
	 * 문장의 숫자를 확정 수치와 대조한다.
	 *
	 * @param summary 검증할 요약 초안
	 * @param metrics 확정 수치. 이 목록에 없는 숫자는 근거가 없다
	 */
	public VerificationResult verify(GeneratedSummary summary, List<SummaryMetric> metrics) {
		return verify(summary, metrics, List.of());
	}

	/**
	 * 숫자와 <b>시점</b>을 함께 대조한다.
	 *
	 * <p>날짜를 검증하지 않으면 챗봇에서 가장 흔한 질문("언제 부족해져요?")의 답이
	 * 무검증으로 나간다. AI 가 시점을 틀리게 말해도 잡지 못하면 사용자가 그 날짜를 믿고
	 * 자금을 준비한다 — 금액을 틀리는 것과 같은 무게의 피해다 (FR-AI-010).
	 *
	 * @param timepoints 확정 시점. 비어 있으면 문장에 날짜가 있으면 안 된다
	 */
	public VerificationResult verify(
			GeneratedSummary summary,
			List<SummaryMetric> metrics,
			List<SummaryTimepoint> timepoints) {

		List<ExtractedFigure> figures = extractor.extract(summary.allSentences());

		// 단위별로 허용 값 집합을 만든다. 같은 값이 여러 지표에 있을 수 있으므로
		// 값 -> 코드 목록이 아니라 값 -> 대표 코드 하나만 기록한다 (진단용).
		Map<MetricUnit, Map<BigDecimal, String>> allowed = new LinkedHashMap<>();
		for (SummaryMetric metric : metrics) {
			allowed.computeIfAbsent(metric.unit(), u -> new LinkedHashMap<>())
					.putIfAbsent(normalize(metric.value()), metric.code());
		}

		int mismatches = 0;
		List<String> codes = new ArrayList<>();

		for (ExtractedFigure figure : figures) {
			Map<BigDecimal, String> byValue = allowed.get(figure.unit());
			if (byValue == null) {
				// 그 단위의 확정 수치가 아예 없다. 근거 없는 숫자다.
				mismatches++;
				continue;
			}
			String code = byValue.get(normalize(figure.value()));
			if (code == null) {
				// 값이 확정 수치에 없다. 환각이거나 예측값이다 (Spec E2).
				mismatches++;
			}
		}

		// 어긋난 지표 코드를 남긴다. 확정 수치에 아예 없는 값은 코드가 없어 개수로만 센다.
		// 값 자체는 절대 담지 않는다 (Spec 설계 7).
		if (mismatches > 0) {
			codes = suspectCodes(figures, allowed);
		}

		DateCheck dates = checkDates(summary, timepoints);
		if (dates.mismatches() > 0) {
			mismatches += dates.mismatches();
			for (String code : dates.codes()) {
				if (!codes.contains(code)) {
					codes.add(code);
				}
			}
		}

		return new VerificationResult(figures.size() + dates.checked(), mismatches, codes);
	}

	/**
	 * 문장의 날짜를 확정 시점과 대조한다.
	 *
	 * <p>문장에 날짜가 있는데 확정 시점 목록이 비어 있으면 <b>전부 불일치다</b> —
	 * 근거 없는 시점을 말한 것이다.
	 *
	 * <p>{@code date} 가 {@code null} 인 시점은 "해당 없음" 이므로 대조 대상이 아니다
	 * (예: 자금 부족이 발생하지 않으면 {@code firstCashGapAt} 가 null 이다, FR-SIM-009).
	 * 그런 시점을 두고 AI 가 날짜를 말하면 잡힌다 — 없는 일을 말한 것이다.
	 */
	private DateCheck checkDates(GeneratedSummary summary, List<SummaryTimepoint> timepoints) {
		List<ExtractedDate> mentioned = extractor.extractDates(summary.allSentences());
		if (mentioned.isEmpty()) {
			return new DateCheck(0, 0, List.of());
		}

		List<SummaryTimepoint> confirmed = timepoints.stream()
				.filter(SummaryTimepoint::exists)
				.toList();

		int mismatches = 0;
		List<String> codes = new ArrayList<>();

		for (ExtractedDate date : mentioned) {
			boolean matched = confirmed.stream().anyMatch(tp -> date.matches(tp.date()));
			if (!matched) {
				mismatches++;
			}
		}

		if (mismatches > 0) {
			// 어느 시점에서 어긋났는지 특정할 수 없다 — 문장의 날짜가 어느 시점을
			// 가리키려 한 것인지 알 방법이 없다. 코드만 남겨 볼 범위를 좁혀 준다.
			confirmed.stream().map(SummaryTimepoint::code)
					.filter(c -> !codes.contains(c)).forEach(codes::add);
		}

		return new DateCheck(mentioned.size(), mismatches, codes);
	}

	/** 날짜 대조 결과. */
	private record DateCheck(int checked, int mismatches, List<String> codes) {
	}

	/**
	 * 자릿수를 맞춘다.
	 *
	 * <p>{@code 25.5} 와 {@code 25.50} 은 같은 값이다. {@link BigDecimal#equals} 는
	 * scale 까지 비교하므로 {@link Map} 키로 쓸 수 없다 — {@link BigDecimal#stripTrailingZeros}
	 * 로 정규화한다.
	 *
	 * <p><b>관용 범위를 두지 않는다.</b> 관용을 두면 그 범위 안의 환각이 통과한다.
	 * 비율은 {@code TwinReadTool} 과 {@link SummaryMetric#percent} 가 이미 소수점 첫째
	 * 자리로 맞춰 놓으므로 완전일치로 충분하다 (Spec 설계 3).
	 */
	private static BigDecimal normalize(BigDecimal value) {
		BigDecimal stripped = value.stripTrailingZeros();
		// 0 은 stripTrailingZeros 가 scale 을 음수로 만들 수 있다 (0E-1 등).
		return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
	}

	/**
	 * 같은 단위의 지표 중 어긋남에 연루된 코드를 고른다.
	 *
	 * <p>어느 지표에서 어긋났는지를 정확히 특정할 수는 없다 — 문장의 숫자가 어느 지표를
	 * 가리키려 한 것인지 알 방법이 없기 때문이다. 그 단위의 지표 코드를 모두 남겨
	 * 개발자가 볼 범위를 좁혀 준다.
	 */
	private static List<String> suspectCodes(
			List<ExtractedFigure> figures, Map<MetricUnit, Map<BigDecimal, String>> allowed) {

		List<String> codes = new ArrayList<>();
		for (ExtractedFigure figure : figures) {
			Map<BigDecimal, String> byValue = allowed.get(figure.unit());
			if (byValue == null || byValue.get(normalize(figure.value())) == null) {
				if (byValue != null) {
					byValue.values().stream().filter(c -> !codes.contains(c)).forEach(codes::add);
				}
			}
		}
		return codes;
	}
}
