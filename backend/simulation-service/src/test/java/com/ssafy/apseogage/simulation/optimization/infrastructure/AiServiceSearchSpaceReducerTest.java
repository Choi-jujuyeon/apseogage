package com.ssafy.apseogage.simulation.optimization.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.simulation.engine.domain.Money;
import com.ssafy.apseogage.simulation.engine.domain.OperatingPolicy;
import com.ssafy.apseogage.simulation.optimization.application.SearchSpaceReducer;
import com.ssafy.apseogage.simulation.optimization.application.SearchSpaceReducer.ReductionRequest;
import com.ssafy.apseogage.simulation.optimization.domain.CardMonthScore;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@link AiServiceSearchSpaceReducer} — {@code AI-I04} 호출·최종 재검증
 * (AI-003, Spec 2026-09-14-ai003-track-b-search-reduction §구현범위 8·9).
 *
 * <p>JDK 내장 {@link HttpServer}로 AI Service를 흉내낸다 — Docker가 필요하지 않다
 * ({@code AiServiceClientContractTest}와 같은 방식).
 */
class AiServiceSearchSpaceReducerTest {

	private HttpServer server;
	private String baseUrl;

	@BeforeEach
	void startServer() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
	}

	@AfterEach
	void stopServer() {
		if (server != null) {
			server.stop(0);
		}
	}

	private void respond(int status, String json) {
		server.createContext("/internal/ai/search-reductions", exchange -> {
			exchange.getRequestBody().readAllBytes();
			byte[] payload = json == null ? new byte[0] : json.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(status, payload.length);
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(payload);
			}
		});
		server.start();
	}

	private static CardMonthScore score(long buffer) {
		return new CardMonthScore(null, 0, Money.of(buffer), false, false);
	}

	private static ReductionRequest request() {
		Map<String, List<YearMonth>> months = new LinkedHashMap<>();
		months.put("card_a", List.of(YearMonth.of(2026, 10), YearMonth.of(2026, 11), YearMonth.of(2026, 12)));
		months.put("card_b", List.of(YearMonth.of(2026, 10), YearMonth.of(2026, 11)));

		Map<String, Map<YearMonth, CardMonthScore>> scores = new LinkedHashMap<>();
		scores.put("card_a", Map.of(
				YearMonth.of(2026, 10), score(500_000L),
				YearMonth.of(2026, 11), score(400_000L),
				YearMonth.of(2026, 12), score(300_000L)));
		scores.put("card_b", Map.of(
				YearMonth.of(2026, 10), score(500_000L),
				YearMonth.of(2026, 11), score(400_000L)));

		return new ReductionRequest(OperatingPolicy.ProfileType.KEEP_RESERVE, months, scores, 3, 1);
	}

	@Test
	@DisplayName("정상 응답이면 축소를 적용하고 rounds를 그대로 전달한다")
	void appliesValidReduction() {
		respond(200, """
				{"reducedCards":[
				  {"cardId":"card_a","months":["2026-10","2026-11"]},
				  {"cardId":"card_b","months":["2026-10"]}
				 ],"resultN":2,"rounds":1,"stopReason":"TARGET_REACHED","targetReached":true}
				""");

		var reducer = new AiServiceSearchSpaceReducer(baseUrl);
		SearchSpaceReducer.Reduction result = reducer.reduce(request());

		assertThat(result.applied()).isTrue();
		assertThat(result.rounds()).isEqualTo(1);
		assertThat(result.reducedMonthsByCard().get("card_a"))
				.containsExactly(YearMonth.of(2026, 10), YearMonth.of(2026, 11));
		assertThat(result.reducedMonthsByCard().get("card_b")).containsExactly(YearMonth.of(2026, 10));
	}

	@Test
	@DisplayName("원본에 없는 월이 섞이면 fail-closed로 축소를 버린다")
	void rejectsMonthOutsideOriginalAllowedSet() {
		respond(200, """
				{"reducedCards":[
				  {"cardId":"card_a","months":["2026-10","2099-01"]},
				  {"cardId":"card_b","months":["2026-10"]}
				 ],"resultN":2,"rounds":1,"stopReason":"TARGET_REACHED","targetReached":true}
				""");

		var reducer = new AiServiceSearchSpaceReducer(baseUrl);
		SearchSpaceReducer.Reduction result = reducer.reduce(request());

		assertThat(result.applied()).isFalse();
	}

	@Test
	@DisplayName("카드가 통째로 빠지면 fail-closed로 축소를 버린다")
	void rejectsMissingCard() {
		respond(200, """
				{"reducedCards":[
				  {"cardId":"card_a","months":["2026-10"]}
				 ],"resultN":1,"rounds":1,"stopReason":"TARGET_REACHED","targetReached":true}
				""");

		var reducer = new AiServiceSearchSpaceReducer(baseUrl);
		SearchSpaceReducer.Reduction result = reducer.reduce(request());

		assertThat(result.applied()).isFalse();
	}

	@Test
	@DisplayName("resultN이 실제 곱과 다르면 fail-closed로 축소를 버린다")
	void rejectsResultNMismatch() {
		respond(200, """
				{"reducedCards":[
				  {"cardId":"card_a","months":["2026-10","2026-11"]},
				  {"cardId":"card_b","months":["2026-10"]}
				 ],"resultN":99,"rounds":1,"stopReason":"TARGET_REACHED","targetReached":true}
				""");

		var reducer = new AiServiceSearchSpaceReducer(baseUrl);
		SearchSpaceReducer.Reduction result = reducer.reduce(request());

		assertThat(result.applied()).isFalse();
	}

	@Test
	@DisplayName("제공자 5xx는 예외를 던지지 않고 Track A 강등(미적용)으로 흡수한다(FR-AI-013)")
	void absorbsProviderFailureWithoutThrowing() {
		respond(503, """
				{"code":"AI_UNAVAILABLE","message":"AI 기능을 일시적으로 사용할 수 없습니다."}
				""");

		var reducer = new AiServiceSearchSpaceReducer(baseUrl);
		SearchSpaceReducer.Reduction result = reducer.reduce(request());

		assertThat(result.applied()).isFalse();
		assertThat(result.rounds()).isZero();
	}

	@Test
	@DisplayName("빈 응답 본문도 예외 없이 미적용으로 흡수한다")
	void absorbsEmptyBody() {
		respond(200, "{}");

		var reducer = new AiServiceSearchSpaceReducer(baseUrl);
		SearchSpaceReducer.Reduction result = reducer.reduce(request());

		assertThat(result.applied()).isFalse();
	}
}
