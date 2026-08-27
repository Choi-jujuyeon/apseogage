package com.ssafy.apseogage.edge.health;

import com.ssafy.apseogage.edge.common.api.ApiPaths;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Edge 는 하위 서비스 Health 를 집계하는 단일 창구다 (아키텍처 v41).
 * Phase 1 에서는 Edge 자신의 상태만 반환하고,
 * 하위 서비스 집계는 Phase 2 에서 컨테이너가 올라온 뒤 붙인다.
 */
@RestController
@RequestMapping(ApiPaths.V1 + "/health")
public class HealthController {

	@GetMapping
	public Map<String, Object> health() {
		return Map.of(
				"service", "edge-api",
				"status", "UP",
				"checkedAt", OffsetDateTime.now());
	}
}
