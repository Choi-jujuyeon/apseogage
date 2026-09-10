package com.ssafy.apseogage.financial.ai.summary.infrastructure;

import com.ssafy.apseogage.financial.ai.summary.application.SummaryGenerationException;
import com.ssafy.apseogage.financial.ai.summary.application.SummaryGenerator;
import com.ssafy.apseogage.financial.ai.summary.domain.GeneratedSummary;
import com.ssafy.apseogage.financial.ai.summary.domain.SafeContext;
import com.ssafy.apseogage.financial.ai.summary.domain.SummaryMetric;
import com.ssafy.apseogage.financial.common.web.RequestIdFilter;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * AI Service 의 {@code AI-I02}(문장 생성)를 부른다.
 *
 * <p><b>이 빈이 있으면 실제 문장이 오고, 없으면 {@code UNAVAILABLE} 이 된다.</b>
 * {@code DiagnosticsSummaryService} 가 {@code Optional} 로 받으므로 미연동도 정상 동작이다
 * ({@code OQ-016}).
 *
 * <p>{@code apseogage.ai.base-url} 이 비어 있으면 이 빈을 만들지 않는다 —
 * <b>주소 없이 등록하면 매 요청이 연결 실패로 20초를 소모한다.</b> 미연동이면 아예
 * 부르지 않는 편이 사용자에게 빠르다.
 *
 * <p><b>{@code @ConditionalOnProperty} 를 쓰지 않는다.</b> 그 조건은 값이 빈 문자열이면
 * "설정됐다"로 판정한다 (빈 값은 {@code "false"} 가 아니므로 match). 환경변수를 주지
 * 않은 배포에서 프로퍼티는 존재하지만 값이 없는 상태가 되므로, 값이 <b>비어 있지 않은지</b>
 * 를 직접 본다.
 *
 * <h2>실패를 감추지 않는다</h2>
 *
 * 장애·타임아웃·형식 오류를 {@link SummaryGenerationException} 으로 던진다. 호출자가
 * {@code UNAVAILABLE} + 수치로 바꾼다 (FR-AI-013). <b>빈 문장을 정상처럼 돌려주지 않는다</b> —
 * 그러면 빈 요약이 검증을 통과해 사용자에게 나간다.
 */
@Component
@ConditionalOnExpression("!'${apseogage.ai.base-url:}'.isBlank()")
public class AiServiceSummaryGenerator implements SummaryGenerator {

	private static final Logger log = LoggerFactory.getLogger(AiServiceSummaryGenerator.class);

	/** {@code AI-15} 응답 예산 25초 안의 LLM 단계 상한 (API 공통규약 §13.5). */
	private static final Duration TIMEOUT = Duration.ofSeconds(20);

	private static final String PURPOSE = "DIAGNOSTICS_SUMMARY";

	private final RestClient restClient;
	private final String baseUrl;

	public AiServiceSummaryGenerator(@Value("${apseogage.ai.base-url}") String baseUrl) {
		this.baseUrl = baseUrl;

		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		// 연결은 짧게. 컨테이너가 없으면 20초를 기다릴 이유가 없다.
		factory.setConnectTimeout(Duration.ofSeconds(2));
		factory.setReadTimeout(TIMEOUT);
		this.restClient = RestClient.builder().requestFactory(factory).build();
	}

	@Override
	public GeneratedSummary generate(SafeContext context) {
		Response body;
		try {
			body = restClient.post()
					.uri(baseUrl + "/internal/ai/narratives")
					.contentType(MediaType.APPLICATION_JSON)
					// 호출 체인 전체에서 같은 requestId 를 쓴다 (API 공통규약 §13.8).
					.header(RequestIdFilter.HEADER, currentRequestId())
					.header("X-Internal-Caller", "financial")
					.body(request(context))
					.retrieve()
					.body(Response.class);
		} catch (RuntimeException e) {
			// 응답 본문을 메시지에 담지 않는다 — 프롬프트가 되돌아올 수 있다 (NFR-032).
			// 4xx·5xx·타임아웃을 구분하지 않는다: 호출자에게는 전부 "못 만들었다"다.
			throw new SummaryGenerationException(
					"AI Service 호출 실패: " + e.getClass().getSimpleName(), e);
		}

		if (body == null) {
			throw new SummaryGenerationException("AI Service 응답이 비어 있다");
		}

		log.debug("문장 생성 응답 수신. body={} limitations={}",
				body.body() == null ? 0 : body.body().size(),
				body.limitations() == null ? 0 : body.limitations().size());

		return new GeneratedSummary(body.headline(), body.body(), body.limitations());
	}

	/**
	 * {@code AI-I02} 요청 본문.
	 *
	 * <p><b>{@link SafeContext} 에 있는 것만 보낸다.</b> 그 타입에 원문 거래·계좌번호를
	 * 담을 필드가 없으므로 여기서도 보낼 수 없다 (NFR-034, FR-AI-019).
	 */
	private static Map<String, Object> request(SafeContext context) {
		return Map.of(
				"purpose", PURPOSE,
				"metrics", context.metrics().stream().map(AiServiceSummaryGenerator::metric).toList(),
				"coverage", Map.of(
						"unclassifiedTransactionCount", context.unclassifiedCount(),
						"unmatchedSettlementCount", context.unmatchedCount()),
				"sources", List.of("STORE"));
	}

	private static Map<String, Object> metric(SummaryMetric m) {
		return Map.of(
				"code", m.code(),
				"label", m.label(),
				"value", m.value(),
				"unit", m.unit().name(),
				"period", Map.of("from", m.from().toString(), "to", m.to().toString()));
	}

	/**
	 * 현재 요청의 추적 ID.
	 *
	 * <p>{@code RequestIdFilter} 가 MDC 에 넣은 값을 쓴다. 없으면 빈 값을 보내고,
	 * AI Service 는 그걸 요구하지 않는다 — 추적이 끊길 뿐 호출이 실패하지는 않는다.
	 */
	private static String currentRequestId() {
		String id = MDC.get(RequestIdFilter.MDC_KEY);
		return id == null ? "" : id;
	}

	/**
	 * {@code AI-I02} 응답.
	 *
	 * <p>{@code followUpQuestions} 는 챗봇용이라 여기서 쓰지 않는다. 필드를 두는 것은
	 * 계약이 주기 때문이고, 무시하면 Jackson 이 실패하지 않도록 선언만 해 둔다.
	 */
	private record Response(
			String headline,
			List<String> body,
			List<String> limitations,
			List<String> followUpQuestions) {
	}
}
