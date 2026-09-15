package com.ssafy.apseogage.simulation.optimization.infrastructure;

import com.ssafy.apseogage.simulation.common.web.RequestIdFilter;
import com.ssafy.apseogage.simulation.optimization.application.SearchSpaceReducer;
import com.ssafy.apseogage.simulation.optimization.domain.AutoPlacementSearch;
import com.ssafy.apseogage.simulation.optimization.domain.CardMonthScoreNormalizer;
import java.time.Duration;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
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
 * AI Service 의 {@code AI-I04}(탐색공간 축소)를 부른다(AI-003,
 * {@code docs/api-spec/internal/ai.md} §AI-I04, Spec 2026-09-14-ai003-track-b-search-reduction).
 *
 * <p><b>{@code @ConditionalOnExpression}을 쓰는 이유</b>는 {@link
 * com.ssafy.apseogage.simulation.ai.explanation.infrastructure.AiServiceExplanationNarrator}와
 * 같다 — 주소가 비어 있으면 이 빈 자체가 만들어지지 않아 호출자가 {@code Optional}로 감지하고
 * Track A로 강등한다(FR-AI-013). {@code @ConditionalOnProperty}는 빈 문자열도 "설정됨"으로 본다.
 *
 * <p><b>예외를 던지지 않는다.</b> 이 클래스가 만나는 모든 실패(미연동·타임아웃·5xx·응답 모양
 * 이상·최종 재검증 실패)는 {@link Reduction#notApplied()}로 흡수한다 — {@link
 * SearchSpaceReducer} 계약이 그렇게 정했다. AI 호출은 트랜잭션 밖이라(Spec §핵심설계 8) 예외로
 * 롤백을 유도할 이유가 없고, 호출자는 실패 종류를 구분할 필요 없이 이 플래그 하나만 본다.
 */
@Component
@ConditionalOnExpression("!'${apseogage.ai.base-url:}'.isBlank()")
public class AiServiceSearchSpaceReducer implements SearchSpaceReducer {

	private static final Logger log = LoggerFactory.getLogger(AiServiceSearchSpaceReducer.class);

	// AI 예산(20초, AI-I04 계약)보다 길게 둔다 — 계약 §4.
	//
	// AI Service 는 라운드마다 **남은 예산**을 LLM 호출 상한으로 넘기므로 어떤 경우에도
	// 20초쯤엔 응답한다. 여기 5초 여유는 네트워크 왕복·JSON 직렬화 몫이다. 같은 20초로
	// 맞추면 Python 이 제때 뱉은 부분 축소안을 이쪽이 먼저 끊어 버린다.
	// Job 전체 예산이 60초라(optimization-timeout) 25초는 부담이 아니다 — 남은 35초 이상이
	// 실제 전수 탐색에 쓰인다.
	private static final Duration TIMEOUT = Duration.ofSeconds(25);

	// Java 쪽 하드 상한 3 — 계약과 같다. AI-I04 요청 필드로도 보낸다.
	private static final int MAX_ROUNDS = 3;

	private final RestClient restClient;
	private final String baseUrl;

	public AiServiceSearchSpaceReducer(@Value("${apseogage.ai.base-url}") String baseUrl) {
		this.baseUrl = baseUrl;
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(Duration.ofSeconds(2));
		factory.setReadTimeout(TIMEOUT);
		this.restClient = RestClient.builder().requestFactory(factory).build();
	}

	@Override
	public Reduction reduce(ReductionRequest request) {
		long currentN = AutoPlacementSearch.searchSpaceSize(request.rankedMonthsByCard());

		Response body;
		try {
			body = restClient.post()
					.uri(baseUrl + "/internal/ai/search-reductions")
					.contentType(MediaType.APPLICATION_JSON)
					.header(RequestIdFilter.HEADER, currentRequestId())
					.header("X-Internal-Caller", "simulation")
					.body(requestBody(request, currentN))
					.retrieve()
					.body(Response.class);
		} catch (RuntimeException e) {
			// 응답 본문을 로그에 남기지 않는다 — 프롬프트가 되돌아올 수 있다 (NFR-034).
			log.warn("탐색공간 축소 호출 실패 — Track A로 강등한다. class={}", e.getClass().getSimpleName());
			return Reduction.notApplied();
		}

		if (body == null || body.reducedCards() == null || body.reducedCards().isEmpty()) {
			log.warn("탐색공간 축소 응답이 비어 있다 — Track A로 강등한다");
			return Reduction.notApplied();
		}

		Map<String, List<YearMonth>> reduced =
				verifyAndConvert(request.rankedMonthsByCard(), body.reducedCards(), body.resultN());
		if (reduced == null) {
			// 최종 재검증 실패 — fail-closed(계약 §4). 재시도하지 않는다.
			log.warn("탐색공간 축소 결과가 재검증에 실패했다 — Track A로 강등한다");
			return Reduction.notApplied();
		}

		// stopReason 을 남긴다 — "줄이긴 했는데 왜 아직 N 이 큰가"를 운영에서 답할 유일한 단서다
		// (TARGET_REACHED 인지 FLOOR_REACHED·LOW_YIELD·PROVIDER_ERROR 인지). 카드 내용·금액은
		// 남기지 않는다(NFR-034).
		log.info("탐색공간 축소 완료. currentN={} resultN={} rounds={} stopReason={} targetReached={}",
				currentN, body.resultN(), body.rounds(), body.stopReason(), body.targetReached());
		return new Reduction(reduced, body.rounds(), true);
	}

	/**
	 * 최종 결과를 1회 재검증한다(계약 §4): ① 카드 집합이 원본과 같은가 ② 남긴 월이 원본 허용월의
	 * 부분집합인가 ③ {@code resultN}이 실제 곱과 맞는가. 하나라도 어기면 {@code null} — 호출자는
	 * fail-closed로 처리한다.
	 */
	private static Map<String, List<YearMonth>> verifyAndConvert(
			Map<String, List<YearMonth>> original, List<ReducedCard> proposal, long claimedResultN) {

		Set<String> proposedIds = proposal.stream().map(ReducedCard::cardId).collect(Collectors.toSet());
		if (!original.keySet().equals(proposedIds)) {
			return null;
		}

		Map<String, List<YearMonth>> result = new LinkedHashMap<>();
		long product = 1;
		for (ReducedCard card : proposal) {
			List<YearMonth> allowed = original.get(card.cardId());
			Set<String> allowedNames = allowed.stream()
					.map(YearMonth::toString)
					.collect(Collectors.toCollection(LinkedHashSet::new));
			List<String> keptNames = card.months();
			if (keptNames == null || keptNames.isEmpty() || !allowedNames.containsAll(keptNames)) {
				return null;
			}
			// 원본 순서(점수 내림차순)를 유지한다 — RankSumEnumerator가 이 순서로 열거한다.
			List<YearMonth> kept = allowed.stream()
					.filter(m -> keptNames.contains(m.toString()))
					.toList();
			result.put(card.cardId(), kept);
			product = Math.multiplyExact(product, kept.size());
		}

		if (product != claimedResultN) {
			return null;
		}
		return result;
	}

	private static Map<String, Object> requestBody(ReductionRequest request, long currentN) {
		Map<String, Map<YearMonth, Integer>> normalized =
				CardMonthScoreNormalizer.normalize(request.scoresByCard(), request.profileType());

		List<Map<String, Object>> cards = new ArrayList<>();
		for (Map.Entry<String, List<YearMonth>> e : request.rankedMonthsByCard().entrySet()) {
			String cardId = e.getKey();
			Map<YearMonth, Integer> scores = normalized.getOrDefault(cardId, Map.of());
			List<Map<String, Object>> months = e.getValue().stream()
					.map(m -> Map.<String, Object>of(
							"month", m.toString(),
							"score", scores.getOrDefault(m, 0)))
					.toList();
			// 잠긴 카드는 rankedMonthsByCard 에 애초에 없다 — 이 서비스는 locked=false만 보낸다.
			cards.add(Map.of("cardId", cardId, "locked", false, "months", months));
		}

		Map<String, Object> body = new LinkedHashMap<>();
		body.put("currentN", currentN);
		body.put("targetN", request.targetN());
		body.put("floorN", request.floorN());
		body.put("operatingPolicy", request.profileType().name());
		body.put("cards", cards);
		body.put("maxRounds", MAX_ROUNDS);
		return body;
	}

	private static String currentRequestId() {
		String id = MDC.get(RequestIdFilter.MDC_KEY);
		return id == null ? "" : id;
	}

	private record ReducedCard(String cardId, List<String> months) {
	}

	/** {@code AI-I04} 응답. */
	private record Response(
			List<ReducedCard> reducedCards, long resultN, int rounds, String stopReason, boolean targetReached) {
	}
}
