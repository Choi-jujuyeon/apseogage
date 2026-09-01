package com.ssafy.apseogage.edge.health.presentation;

import com.ssafy.apseogage.edge.common.api.ApiPaths;
import com.ssafy.apseogage.edge.health.application.HealthAggregator;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 배포 판정용 집계 Health (체크리스트 §7, 가이드 §7-2).
 *
 * <p><b>{@code /internal} 아래에 두는 이유</b>: 응답이 하위 서비스 구성과 각각의 상태를
 * 그대로 드러낸다. 공개 {@code /api/v1/health} 에 붙이면 내부 토폴로지가 인터넷에 노출된다.
 * Nginx 는 {@code location /internal/} 을 {@code deny all} 로 막는다.
 *
 * <p>공개 {@code /api/v1/health} 는 Edge 자신의 상태만 반환하도록 그대로 둔다.
 *
 * <p>호출 경로: {@code infra/deploy.sh} 가 {@code docker compose exec edge-api curl} 로
 * 컨테이너 안에서 부른다. 외부에서 닿지 않는다.
 */
@RestController
@RequestMapping(ApiPaths.INTERNAL + "/health")
public class InternalHealthController {

	private final HealthAggregator aggregator;

	public InternalHealthController(HealthAggregator aggregator) {
		this.aggregator = aggregator;
	}

	/**
	 * 하나라도 DOWN 이면 {@code status} 가 DOWN 이다.
	 *
	 * <p>HTTP 상태는 항상 200 이다. 503 을 주면 {@code curl -f} 가 본문을 버려서
	 * "어느 서비스가 죽었는지" 를 배포 로그에서 볼 수 없다. 판정은 본문의 {@code status} 로 한다.
	 */
	@GetMapping
	public Map<String, String> aggregate() {
		return aggregator.aggregate();
	}
}
