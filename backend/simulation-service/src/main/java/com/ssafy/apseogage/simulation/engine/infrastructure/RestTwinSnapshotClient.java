package com.ssafy.apseogage.simulation.engine.infrastructure;

import com.ssafy.apseogage.simulation.common.web.RequestIdFilter;
import com.ssafy.apseogage.simulation.engine.application.TwinSnapshotPort;
import com.ssafy.apseogage.simulation.engine.domain.CashflowEntry;
import com.ssafy.apseogage.simulation.engine.domain.Money;
import com.ssafy.apseogage.simulation.engine.domain.TwinSnapshot;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * FIN-I01 — {@code GET /internal/twins/{businessId}/versions/{twinVersion}} 호출.
 *
 * <p>compose private-network 안의 호출이다 (규약 §13.2). 사용자 문맥은 헤더로 넘긴다 —
 * 도메인 서비스는 필수 헤더가 없으면 401 로 거절한다 (fail-closed, OQ-013).
 *
 * <p>응답을 Engine 입력({@link TwinSnapshot})으로 옮긴다. FIN-I01 은 원문 거래를 담지 않고
 * 집계만 주므로 (NFR-032) 여기서 <b>반복 흐름을 기간 안의 날짜로 펼친다</b>:
 * <ul>
 *   <li>{@code recurringFlows[].dayOfMonth} → 기준일부터 horizon 끝까지 매월 그 날. 월말을 넘으면 말일 ({@code PLANNED})
 *   <li>{@code expectedFlows[].expectedAt} → 그 날 한 번 ({@code EXPECTED})
 *   <li>{@code currentCashBalance} → 시작 잔액
 * </ul>
 *
 * <p>Money 는 원 단위 정수다. 응답에 소수가 오면 계약 위반이라 그대로 실패시킨다.
 */
@Component
public class RestTwinSnapshotClient implements TwinSnapshotPort {

	private static final Logger log = LoggerFactory.getLogger(RestTwinSnapshotClient.class);

	/** FIN-I01 계약이 정한 타임아웃. Snapshot 하나 읽는 데 이보다 오래 걸리면 Financial 이 아픈 것이다. */
	private static final Duration TIMEOUT = Duration.ofSeconds(3);
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final RestClient restClient;

	public RestTwinSnapshotClient(
			@Value("${apseogage.financial.base-url}") String financialBaseUrl) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(TIMEOUT);
		factory.setReadTimeout(TIMEOUT);
		this.restClient = RestClient.builder()
				.baseUrl(financialBaseUrl)
				.requestFactory(factory)
				.build();
	}

	@Override
	public Fetched fetch(long businessId, long storeId, long twinVersion, String requestId) {
		Map<String, Object> body;
		try {
			body = restClient.get()
					.uri("/internal/twins/{businessId}/versions/{twinVersion}", businessId, twinVersion)
					.header("X-Business-Id", Long.toString(businessId))
					.header("X-Store-Id", Long.toString(storeId))
					.header(RequestIdFilter.HEADER, requestId)
					.header("X-Internal-Caller", "simulation-service")
					.retrieve()
					.body(new org.springframework.core.ParameterizedTypeReference<Map<String, Object>>() {});
		} catch (HttpClientErrorException e) {
			if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
				// 고정한 버전이 없다. 최신으로 몰래 대체하지 않는다 (BR-020).
				throw new TwinNotFoundException(
						"Twin 버전이 없다: businessId=" + businessId + " twinVersion=" + twinVersion);
			}
			// 409 TWIN_NOT_READY·401 등 — 지금은 못 받지만 상태가 바뀌면 받을 수 있다.
			throw new TwinUnavailableException("Twin 조회 거절 status=" + e.getStatusCode(), e);
		} catch (RestClientException e) {
			// 연결 불가·타임아웃·5xx. 재시도 대상이다.
			log.warn("Twin 조회 실패 businessId={} twinVersion={} requestId={}",
					businessId, twinVersion, requestId, e);
			throw new TwinUnavailableException("Twin 조회 실패", e);
		}
		if (body == null) {
			throw new TwinUnavailableException("Twin 응답이 비어 있다", null);
		}
		return toFetched(body, storeId, twinVersion);
	}

	/** 기준일부터 {@code horizonMonths} 를 넉넉히 덮도록 13개월치를 펼친다 — Engine 이 기간 밖은 버린다. */
	private static Fetched toFetched(Map<String, Object> body, long storeId, long twinVersion) {
		LocalDate baseDate = OffsetDateTime.parse(str(body, "asOf")).atZoneSameInstant(KST).toLocalDate();
		long twinVersionId = lng(body.get("twinVersionId"));
		long versionNo = lng(body.get("versionNo"));
		if (versionNo != twinVersion) {
			// 요청한 버전과 다른 것이 오면 그 결과는 이 Job 의 결과가 아니다.
			throw new TwinUnavailableException(
					"요청한 twinVersion=" + twinVersion + " 인데 versionNo=" + versionNo + " 가 왔다", null);
		}

		List<CashflowEntry> entries = new ArrayList<>();
		LocalDate horizonEnd = baseDate.plusMonths(13);

		for (Map<String, Object> flow : list(body.get("recurringFlows"))) {
			Money amount = signed(flow);
			int dayOfMonth = (int) lng(flow.get("dayOfMonth"));
			YearMonth ym = YearMonth.from(baseDate);
			while (!ym.atDay(1).isAfter(horizonEnd)) {
				LocalDate date = ym.atDay(Math.min(dayOfMonth, ym.lengthOfMonth()));
				if (!date.isBefore(baseDate)) {
					entries.add(new CashflowEntry(date, amount, CashflowEntry.Origin.PLANNED));
				}
				ym = ym.plusMonths(1);
			}
		}
		for (Map<String, Object> flow : list(body.get("expectedFlows"))) {
			LocalDate date = OffsetDateTime.parse(str(flow, "expectedAt"))
					.atZoneSameInstant(KST).toLocalDate();
			entries.add(new CashflowEntry(date, signed(flow), CashflowEntry.Origin.EXPECTED));
		}

		TwinSnapshot snapshot = new TwinSnapshot(
				storeId,
				twinVersion,
				Money.of(lng(body.get("currentCashBalance"))),
				// 최소 유지 잔액은 Snapshot 에 없다. Worker 가 입력에서 받아 덧씌운다.
				Money.ZERO,
				entries);
		return new Fetched(snapshot, twinVersionId, baseDate);
	}

	/** {@code direction} 이 OUT 이면 음수다 — Engine 은 부호로 유입·유출을 가른다. */
	private static Money signed(Map<String, Object> flow) {
		long amount = lng(flow.get("amount"));
		return Money.of("OUT".equals(flow.get("direction")) ? -amount : amount);
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> list(Object v) {
		return v == null ? List.of() : (List<Map<String, Object>>) v;
	}

	private static String str(Map<String, Object> m, String key) {
		Object v = m.get(key);
		if (v == null) {
			throw new TwinUnavailableException("FIN-I01 응답에 " + key + " 가 없다", null);
		}
		return v.toString();
	}

	private static long lng(Object v) {
		if (v instanceof Integer || v instanceof Long) {
			return ((Number) v).longValue();
		}
		if (v instanceof Number n && n.doubleValue() == Math.rint(n.doubleValue())) {
			return n.longValue();
		}
		throw new TwinUnavailableException("FIN-I01 금액·ID 는 정수여야 한다: " + v, null);
	}
}
