package com.ssafy.apseogage.financial.ai.summary.application;

import com.ssafy.apseogage.financial.ai.summary.domain.DiagnosticsSummary;
import com.ssafy.apseogage.financial.ai.summary.domain.GeneratedSummary;
import com.ssafy.apseogage.financial.ai.summary.domain.SafeContext;
import com.ssafy.apseogage.financial.ai.summary.domain.SummaryMetric;
import com.ssafy.apseogage.financial.ai.summary.domain.SummaryStatus;
import com.ssafy.apseogage.financial.ai.toolgateway.domain.AiRequestContext;
import com.ssafy.apseogage.financial.ai.toolgateway.domain.ReadOnlyTool;
import com.ssafy.apseogage.financial.ai.toolgateway.domain.ToolCode;
import com.ssafy.apseogage.financial.common.error.BusinessException;
import com.ssafy.apseogage.financial.common.error.ErrorCode;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 진단 요약을 조립한다 (AI-15, FR-AI-022).
 *
 * <pre>
 * 조회 → Safe Context → 생성 → 추출 → 대조 → 조립
 * </pre>
 *
 * <p><b>HTTP 를 모른다.</b> {@link AiRequestContext} 를 인자로 받는다 — 서비스 간
 * 사용자·사업장 문맥 전달 규약이 정해지지 않았기 때문이다
 * ({@code docs/open-questions.md} 의 {@code OQ-013}). 규약이 정해지면 Controller 가
 * 그 값을 만들어 넘기면 되고, 이 클래스는 다시 손대지 않는다.
 *
 * <p><b>숫자는 Twin, 문장만 AI 다.</b> AI 가 만든 문장의 금액·비율을 확정 수치와 대조해
 * 하나라도 다르면 요약 전체를 버린다 (FR-AI-010).
 */
@Service
public class DiagnosticsSummaryService {

	private static final Logger log = LoggerFactory.getLogger(DiagnosticsSummaryService.class);

	/** 폐기 안내. 사용자에게 그대로 노출한다. */
	private static final String DISCARDED_NOTICE =
			"요약이 계산 결과와 일치하지 않아 표시하지 않습니다. 아래 수치를 확인해 주세요.";

	/**
	 * 안전정책 폐기 안내.
	 *
	 * <p>숫자 불일치와 <b>다른 문구를 쓴다.</b> 같은 문구를 쓰면 사용자가 "계산이
	 * 틀렸나" 로 오해한다 — 수치는 정상이고 문장만 기준에 맞지 않은 경우다.
	 */
	private static final String SAFETY_DISCARDED_NOTICE =
			"요약이 안내 기준에 맞지 않아 표시하지 않습니다. 아래 수치를 확인해 주세요.";

	/** 미제공 안내. AI 장애임을 알리되 수치는 볼 수 있음을 밝힌다. */
	private static final String UNAVAILABLE_NOTICE =
			"요약을 지금 만들 수 없습니다. 아래 수치는 정상입니다.";

	private final ReadOnlyTool twinReadTool;
	private final MetricAssembler assembler;

	/**
	 * AI Service 연동 지점. <b>미연동이면 비어 있다.</b>
	 *
	 * <p>구현체가 없을 때 Fake 를 기본 빈으로 두지 않는다 — 운영에 배포되면 가짜 요약이
	 * 사용자에게 나간다. 대신 {@code UNAVAILABLE} 로 정직하게 알리고 수치는 그대로
	 * 반환한다 (FR-AI-013). {@code S15P21A308-340} 이 미연동 Tool 을
	 * {@code CAPABILITY_NOT_INTEGRATED} 로 다룬 것과 같은 원칙이다.
	 */
	private final SummaryGenerator generator;

	private final SummaryVerifier verifier;

	/** 금융 안전정책 판정 (FR-AI-009, FR-AI-011, FR-AI-012). */
	private final SafetyPolicyGuard safetyGuard;

	public DiagnosticsSummaryService(
			List<ReadOnlyTool> tools,
			MetricAssembler assembler,
			Optional<SummaryGenerator> generator,
			SummaryVerifier verifier,
			SafetyPolicyGuard safetyGuard) {

		this.twinReadTool = tools.stream()
				.filter(t -> t.code() == ToolCode.TWIN_SUMMARY_READ)
				.findFirst()
				.orElseThrow(() -> new IllegalStateException(
						"TWIN_SUMMARY_READ Tool 이 없다. 진단 요약의 근거를 읽을 수 없다."));
		this.assembler = assembler;
		this.generator = generator.orElse(null);
		this.verifier = verifier;
		this.safetyGuard = safetyGuard;

		if (this.generator == null) {
			log.info("SummaryGenerator 구현체가 없다. 진단 요약은 UNAVAILABLE 로 응답하고 "
					+ "수치만 반환한다 (OQ-012 · OQ-015 결정 대기).");
		}
	}

	/**
	 * 요청 월의 요약을 만든다.
	 *
	 * @param context 사용자·사업장 문맥. Gateway 가 판정한 값이어야 한다 (NFR-007)
	 * @param month   요약 대상 월
	 * @throws BusinessException {@code TWIN_NOT_READY} — 확정 Twin 이 없다.
	 *                           {@code VALIDATION_ERROR} — 미래 월 ({@code TwinReadTool} 이 판정)
	 */
	public DiagnosticsSummary summarize(AiRequestContext context, YearMonth month) {
		// 1. 조회. Tool 이 돌려주는 값이 이 요약의 금융 정본이다.
		Map<String, Object> payload = twinReadTool.read(context, Map.of("month", month.toString()));

		if (payload.isEmpty()) {
			// 확정 Twin 이 없다. 0원 요약을 만들면 사용자가 "매출 0원" 으로 읽는다.
			throw new BusinessException(ErrorCode.TWIN_NOT_READY);
		}

		List<SummaryMetric> metrics = assembler.assemble(payload);
		DiagnosticsSummary.Basis basis = basisOf(payload);
		DiagnosticsSummary.Coverage coverage = coverageOf(payload);

		// 2. Safe Context. 이 타입 밖의 것은 LLM 에 갈 수 없다 (NFR-034).
		SafeContext safe = new SafeContext(
				month, metrics,
				coverage.unclassifiedTransactionCount(),
				coverage.unmatchedSettlementCount(),
				intOrNull(payload.get("dataCoverageDays")),
				(String) payload.get("confidenceLevel"));

		if (generator == null) {
			// AI Service 미연동. 오류가 아니다 — 아직 안 된 것이다.
			return unavailable(month, metrics, basis, coverage);
		}

		// 3. 생성. 실패해도 수치는 이미 손에 있으므로 화면을 막지 않는다 (FR-AI-013).
		GeneratedSummary draft;
		try {
			draft = generator.generate(safe);
		} catch (RuntimeException e) {
			// SummaryGenerationException 뿐 아니라 어떤 런타임 예외도 여기서 막는다.
			// 구현체가 무엇을 던지든 AI 장애가 화면을 막아서는 안 된다 (FR-AI-013).
			// 프롬프트·응답 본문을 로그에 남기지 않는다 (명세 §6). 예외 종류만 남긴다.
			log.warn("요약 생성 실패. 수치만 반환한다. cause={}", e.getClass().getSimpleName());
			return unavailable(month, metrics, basis, coverage);
		}

		if (draft == null || draft.isBlank()) {
			// 예외 없이 빈 응답이 오는 경우가 있다 — 안전 필터나 빈 구조화 출력이다.
			// 통과시키면 빈 요약이 VERIFIED 로 나간다.
			log.warn("요약 생성 결과가 비어 있다. 수치만 반환한다.");
			return unavailable(month, metrics, basis, coverage);
		}

		// 4~5. 추출·대조. 전부 아니면 전무다 (FR-AI-010).
		VerificationResult verification = verifier.verify(draft, metrics);

		if (!verification.passed()) {
			// 어긋난 값은 남기지 않는다. 지표 코드만 남긴다 (Spec 설계 7).
			log.warn("요약 교차검증 실패. 폐기한다. checked={} mismatch={} codes={}",
					verification.checkedFigures(), verification.mismatchCount(),
					verification.mismatchedCodes());
			return new DiagnosticsSummary(
					month, SummaryStatus.DISCARDED,
					null, null,
					metrics, basis, coverage,
					// 폐기된 문장의 한계 문구는 근거가 없다. 함께 버린다.
					List.of(),
					DISCARDED_NOTICE, verification);
		}

		// 6. 안전정책. 숫자가 맞아도 해서는 안 되는 말이 있다 (FR-AI-009·011·012).
		//    재생성하지 않는다 — 같은 성향이 재현될 가능성이 높고, 재시도 정책 재설계는
		//    S15P21A308-298 범위다.
		SafetyPolicyGuard.Verdict safety = safetyGuard.inspect(draft.allSentences());

		if (!safety.passed()) {
			// 위반 문장 원문은 남기지 않는다. 사유 종류만 남긴다 (NFR-034).
			log.warn("요약 안전정책 위반. 폐기한다. reasons={}", safety.reasons());
			return new DiagnosticsSummary(
					month, SummaryStatus.DISCARDED,
					null, null,
					metrics, basis, coverage,
					List.of(),
					SAFETY_DISCARDED_NOTICE, verification);
		}

		log.debug("요약 교차검증 통과. checked={} twinVersion={}",
				verification.checkedFigures(), basis.twinVersion());

		return new DiagnosticsSummary(
				month, SummaryStatus.VERIFIED,
				draft.headline(), draft.body(),
				metrics, basis, coverage,
				draft.limitations(),
				null, verification);
	}

	/** AI 를 쓸 수 없었다. 수치는 그대로 반환한다 (Spec 설계 6). */
	private static DiagnosticsSummary unavailable(
			YearMonth month, List<SummaryMetric> metrics,
			DiagnosticsSummary.Basis basis, DiagnosticsSummary.Coverage coverage) {

		return new DiagnosticsSummary(
				month, SummaryStatus.UNAVAILABLE,
				null, null,
				metrics, basis, coverage,
				List.of(),
				UNAVAILABLE_NOTICE,
				new VerificationResult(0, 0, List.of()));
	}

	private static DiagnosticsSummary.Basis basisOf(Map<String, Object> payload) {
		return new DiagnosticsSummary.Basis(
				((Number) payload.get("twinVersion")).longValue(),
				(OffsetDateTime) payload.get("asOf"),
				(OffsetDateTime) payload.get("sourceSyncedAt"),
				// 이 Tool 은 최신 확정 버전만 읽으므로 항상 최신이다.
				// 필드는 계약에 있으므로 채우되, 판정 근거가 생기면 여기를 고친다.
				false);
	}

	private static DiagnosticsSummary.Coverage coverageOf(Map<String, Object> payload) {
		return new DiagnosticsSummary.Coverage(
				intOr0(payload.get("unclassifiedTransactionCount")),
				intOr0(payload.get("unmatchedSettlementCount")));
	}

	private static int intOr0(Object value) {
		return value instanceof Number n ? n.intValue() : 0;
	}

	private static Integer intOrNull(Object value) {
		return value instanceof Number n ? n.intValue() : null;
	}
}
