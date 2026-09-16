package com.ssafy.apseogage.simulation.ai.commercialarea.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.apseogage.simulation.ai.commercialarea.domain.CommercialAreaDataset;
import com.ssafy.apseogage.simulation.ai.commercialarea.domain.CommercialAreaStat;
import com.ssafy.apseogage.simulation.ai.commercialarea.domain.YearQuarter;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * 서울시 상권분석서비스 OpenAPI 를 참조 테이블로 적재한다 (Spec §핵심 설계 2).
 *
 * <p><b>런타임 조회 경로가 아니다.</b> 챗봇이 질문마다 부르는 것은
 * {@code CommercialAreaReadTool} 이고 그쪽은 우리 테이블만 읽는다. 분기 갱신 자료를
 * 질문마다 외부로 부르면 제공 기관의 응답 시간이 챗봇의 40초 예산 안으로 들어오고,
 * 인증키가 사용자 요청 경로에 놓인다.
 *
 * <p>두 자료를 같은 기준 분기로 합친다.
 *
 * <pre>
 * VwsmAdstrdSelngW  추정매출-행정동  → 분기 총매출·매출건수
 * VwsmAdstrdStorW   점포-행정동      → 동종업종 점포수 (평균의 분모)
 * </pre>
 *
 * <p><b>인증키가 없으면 이 빈은 만들어지지 않는다.</b> 그래도 Tool 과 조회는 동작한다 —
 * 자료가 비어 있을 뿐이고 그건 {@code NO_DATA_AVAILABLE} 이다. 키를 코드·설정에 넣지
 * 않는다 (CLAUDE.md §9). {@code @ConditionalOnProperty} 를 쓰지 않는 이유는 그 조건이
 * 빈 문자열을 "설정됨" 으로 보기 때문이다.
 *
 * <p>원자료는 공공누리 1유형(출처표시, 상업적 이용·변경 가능)이라 재배포·가공에 제약이
 * 없다. 출처는 {@code commercial_area_dataset} 에 남고 답변의 {@code sources[]} 로 나간다.
 */
@Component
@ConditionalOnExpression("!'${apseogage.commercial-area.seoul-api-key:}'.isBlank()")
public class SeoulCommercialAreaLoader {

	private static final Logger log = LoggerFactory.getLogger(SeoulCommercialAreaLoader.class);

	/** 추정매출-행정동. */
	private static final String SALES_SERVICE = "VwsmAdstrdSelngW";

	/** 점포-행정동. */
	private static final String STORE_SERVICE = "VwsmAdstrdStorW";

	/** 제공 기관이 정한 1회 최대 건수. 넘기면 {@code ERROR-336} 이다. */
	private static final int PAGE_SIZE = 1000;

	/**
	 * 한 번의 적재가 읽을 최대 페이지.
	 *
	 * <p>행정동 약 425개 × 업종 약 100개 = 4만여 행이라 50페이지면 한 분기를 덮는다.
	 * 상한을 두는 이유는 제공 기관이 페이징 끝을 잘못 알려줄 때 무한히 도는 것을
	 * 막기 위해서다.
	 */
	private static final int MAX_PAGES = 60;

	private static final Duration TIMEOUT = Duration.ofSeconds(30);

	private static final CommercialAreaDataset DATASET = new CommercialAreaDataset(
			"서울열린데이터광장",
			"서울시 상권분석서비스(추정매출-행정동)",
			"https://data.seoul.go.kr/dataList/OA-22175/S/1/datasetView.do",
			"공공누리 1유형");

	private final JdbcCommercialAreaRepository repository;
	private final Clock clock;
	private final RestClient restClient;
	private final String apiKey;
	private final String baseUrl;

	public SeoulCommercialAreaLoader(
			JdbcCommercialAreaRepository repository,
			Clock clock,
			@Value("${apseogage.commercial-area.seoul-api-key}") String apiKey,
			@Value("${apseogage.commercial-area.seoul-base-url:http://openapi.seoul.go.kr:8088}")
			String baseUrl) {

		this.repository = repository;
		this.clock = clock;
		this.apiKey = apiKey;
		this.baseUrl = baseUrl;

		org.springframework.http.client.SimpleClientHttpRequestFactory factory =
				new org.springframework.http.client.SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(Duration.ofSeconds(3));
		factory.setReadTimeout(TIMEOUT);
		this.restClient = RestClient.builder().requestFactory(factory).build();
	}

	/**
	 * 한 분기를 적재한다.
	 *
	 * <p>같은 분기를 두 번 적재해도 행이 중복되지 않는다 —
	 * {@code commercial_area_stat_uk} 가 충돌 대상이고 UPDATE 로 떨어진다.
	 *
	 * <p><b>점포수가 없는 행도 적재한다.</b> 빼면 "그 동네 매출 자료가 아예 없다" 가 되는데
	 * 사실은 "평균을 낼 분모가 없다" 다. 총매출은 답할 수 있다.
	 *
	 * @return 반영된 행 수
	 */
	public int load(YearQuarter quarter) {
		OffsetDateTime now = OffsetDateTime.now(clock);

		Map<String, Integer> storeCounts = fetchStoreCounts(quarter);
		List<CommercialAreaStat> stats = fetchSales(quarter, storeCounts, now);

		if (stats.isEmpty()) {
			log.warn("ai.commercial_area.load quarter={} rows=0 — 제공 기관에 해당 분기 자료가 없다",
					quarter.code());
			return 0;
		}

		long datasetId = repository.upsertDataset(DATASET, now);
		int applied = repository.upsertStats(datasetId, stats, now);

		log.info("ai.commercial_area.load quarter={} fetched={} applied={} storeCountRows={}",
				quarter.code(), stats.size(), applied, storeCounts.size());
		return applied;
	}

	/**
	 * 점포수를 먼저 통째로 읽어 둔다.
	 *
	 * <p>매출 행마다 점포 API 를 부르면 4만 번 호출이 된다. 두 자료의 행 수가 같은
	 * 규모이므로 한쪽을 메모리에 올리는 편이 값싸다.
	 *
	 * <p>키는 {@code 행정동코드|업종코드} 다.
	 */
	private Map<String, Integer> fetchStoreCounts(YearQuarter quarter) {
		Map<String, Integer> out = new LinkedHashMap<>();
		for (JsonNode row : rows(STORE_SERVICE, quarter)) {
			String key = key(text(row, "ADSTRD_CD"), text(row, "SVC_INDUTY_CD"));
			Integer count = integer(row, "SIMILR_INDUTY_STOR_CO");
			if (key != null && count != null) {
				out.put(key, count);
			}
		}
		return out;
	}

	private List<CommercialAreaStat> fetchSales(
			YearQuarter quarter, Map<String, Integer> storeCounts, OffsetDateTime sourceUpdatedAt) {

		List<CommercialAreaStat> out = new ArrayList<>();

		for (JsonNode row : rows(SALES_SERVICE, quarter)) {
			String dongCode = text(row, "ADSTRD_CD");
			String industryCode = text(row, "SVC_INDUTY_CD");
			Long amount = number(row, "THSMON_SELNG_AMT");
			if (dongCode == null || industryCode == null || amount == null) {
				// 원자료 한 행이 깨졌다고 적재 전체를 멈출 이유가 없다. 그 행만 건너뛴다.
				continue;
			}

			// 원자료의 기준 분기를 그대로 쓴다. 요청한 분기와 다를 수 있고, 그때 요청값으로
			// 덮어쓰면 DB 의 기준 기간이 실제 자료와 어긋난다 (BR-045 "기준 기간 표시").
			YearQuarter rowQuarter = YearQuarter.parse(text(row, "STDR_YYQU_CD"));
			if (rowQuarter == null) {
				continue;
			}

			Integer storeCount = storeCounts.get(key(dongCode, industryCode));

			out.add(new CommercialAreaStat(
					dongCode,
					textOrEmpty(row, "ADSTRD_CD_NM"),
					industryCode,
					textOrEmpty(row, "SVC_INDUTY_CD_NM"),
					rowQuarter,
					amount,
					numberOrZero(row, "THSMON_SELNG_CO"),
					storeCount,
					// 두 자료를 같은 분기로 맞춰 읽었으므로 점포수의 기준도 그 분기다.
					// 제공 기관이 한쪽만 갱신하면 여기가 달라지고, 그 사실이 답변의
					// limitations 로 나간다 (Spec §핵심 설계 4).
					storeCount == null ? null : quarter,
					sourceUpdatedAt,
					DATASET));
		}

		return out;
	}

	/** 페이징을 끝까지 돈다. {@code list_total_count} 를 믿되 {@link #MAX_PAGES} 로 막는다. */
	private List<JsonNode> rows(String service, YearQuarter quarter) {
		List<JsonNode> out = new ArrayList<>();

		for (int page = 0; page < MAX_PAGES; page++) {
			int start = page * PAGE_SIZE + 1;
			int end = start + PAGE_SIZE - 1;

			JsonNode body = get(service, start, end, quarter);
			JsonNode envelope = body == null ? null : body.path(service);
			JsonNode rows = envelope == null ? null : envelope.path("row");

			if (rows == null || !rows.isArray() || rows.isEmpty()) {
				break;
			}
			rows.forEach(out::add);

			int total = envelope.path("list_total_count").asInt(0);
			if (total > 0 && end >= total) {
				break;
			}
		}

		return out;
	}

	private JsonNode get(String service, int start, int end, YearQuarter quarter) {
		try {
			// 인증키는 경로 변수로 넘긴다 — 문자열 연결로 URL 을 만들면 로그·예외 메시지에
			// 그대로 찍힐 수 있다. 예외 메시지에도 URL 을 담지 않는다 (CLAUDE.md §9).
			return restClient.get()
					.uri(baseUrl + "/{key}/json/{service}/{start}/{end}/{quarter}/",
							apiKey, service, start, end, quarter.code())
					.retrieve()
					.body(JsonNode.class);
		} catch (RuntimeException e) {
			throw new IllegalStateException(
					"서울시 상권 자료 조회 실패: " + service + " " + e.getClass().getSimpleName(), e);
		}
	}

	private static String key(String dongCode, String industryCode) {
		return dongCode == null || industryCode == null ? null : dongCode + "|" + industryCode;
	}

	private static String text(JsonNode row, String field) {
		JsonNode node = row.path(field);
		return node.isMissingNode() || node.isNull() ? null : node.asText().trim();
	}

	private static String textOrEmpty(JsonNode row, String field) {
		String value = text(row, field);
		return value == null ? "" : value;
	}

	/**
	 * 금액·건수를 읽는다.
	 *
	 * <p>원자료는 금액을 문자열로 줄 때가 있고 소수점이 붙기도 한다. <b>원 단위 정수로
	 * 내린다</b> (CLAUDE.md §14) — 반올림하면 합계가 실제보다 커진다.
	 */
	private static Long number(JsonNode row, String field) {
		JsonNode node = row.path(field);
		if (node.isMissingNode() || node.isNull()) {
			return null;
		}
		if (node.isNumber()) {
			return node.longValue();
		}
		String raw = node.asText().trim();
		if (raw.isEmpty()) {
			return null;
		}
		try {
			return new java.math.BigDecimal(raw).setScale(0, java.math.RoundingMode.DOWN)
					.longValueExact();
		} catch (NumberFormatException | ArithmeticException e) {
			return null;
		}
	}

	private static long numberOrZero(JsonNode row, String field) {
		Long value = number(row, field);
		return value == null ? 0L : value;
	}

	private static Integer integer(JsonNode row, String field) {
		Long value = number(row, field);
		return value == null ? null : Math.toIntExact(value);
	}
}
