package com.ssafy.apseogage.financial.integration.infrastructure.seed;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@link SeedDataset} 캐시.
 *
 * <p>생성이 싸지 않고(12개월 x 4결제수단 = 1,400여 행) 같은 사업장·같은 기준월이면 결과가
 * 같으므로 한 번만 만든다. 캐시가 없으면 "두 번 호출해도 같은 결과" 를 매번 재생성으로
 * 확인하게 되는데, 그 자체가 결정성의 좋은 검증이라 캐시 키에 기준월을 포함해 둔다.
 *
 * <p>기준월은 <b>지난달 말일</b>이다. 이번 달을 포함하지 않는 이유는 진행 중인 달이
 * 부분 데이터라 월 단위 비교(백테스트)를 왜곡하기 때문이다.
 */
public class SeedDatasets {

	private final Clock clock;
	private final Map<String, SeedDataset> cache = new ConcurrentHashMap<>();

	public SeedDatasets(Clock clock) {
		this.clock = clock;
	}

	public SeedDataset forBusiness(Long businessId) {
		LocalDate anchor = anchorMonthEnd();
		return cache.computeIfAbsent(businessId + "@" + anchor, key -> SeedDataset.of(businessId, anchor));
	}

	private LocalDate anchorMonthEnd() {
		LocalDate today = LocalDate.now(clock);
		return today.withDayOfMonth(1).minusDays(1);
	}
}
