package com.ssafy.apseogage.edge.health.application;

import com.ssafy.apseogage.edge.health.domain.ServiceHealth;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Edge 가 하위 서비스 상태를 종합한다 (아키텍처 v41 — Edge 는 단일 창구, 가이드 §7-2).
 *
 * <p>배포 판정이 이 결과를 쓴다. {@code infra/deploy.sh} 가
 * {@code /internal/health} 를 호출해 {@code "status":"UP"} 이 아니면 자동 롤백한다.
 * 그래서 판정 규칙이 느슨하면 깨진 배포가 통과하고, 과하면 정상 배포가 롤백된다.
 *
 * <p><b>규칙: 하나라도 DOWN 이면 전체 DOWN.</b> 부분 정상을 UP 으로 보고하지 않는다.
 */
@Service
public class HealthAggregator {

	private final HealthProbe probe;
	private final Map<String, String> serviceUrls;

	public HealthAggregator(HealthProbe probe, HealthTargets targets) {
		this.probe = probe;
		this.serviceUrls = targets.asMap();
	}

	/**
	 * @return 가이드 §7-2 형식. {@code {"status":"UP","financial":"UP",...}}
	 */
	public Map<String, String> aggregate() {
		// LinkedHashMap — 응답 키 순서를 고정한다. 순서가 흔들리면 로그 비교가 어렵다.
		Map<String, String> result = new LinkedHashMap<>();
		boolean allUp = true;

		for (Map.Entry<String, String> entry : serviceUrls.entrySet()) {
			ServiceHealth health = probe.probe(entry.getKey(), entry.getValue());
			result.put(entry.getKey(), health.name());
			if (health != ServiceHealth.UP) {
				allUp = false;
			}
		}

		// status 를 맨 앞에 둔다. 사람이 먼저 보는 값이다.
		Map<String, String> ordered = new LinkedHashMap<>();
		ordered.put("status", allUp ? ServiceHealth.UP.name() : ServiceHealth.DOWN.name());
		ordered.putAll(result);
		return ordered;
	}
}
