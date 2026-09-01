package com.ssafy.apseogage.edge.health;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.edge.health.application.HealthAggregator;
import com.ssafy.apseogage.edge.health.application.HealthProbe;
import com.ssafy.apseogage.edge.health.application.HealthTargets;
import com.ssafy.apseogage.edge.health.domain.ServiceHealth;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * 배포 성공/실패 판정 규칙 (체크리스트 §7).
 *
 * <p>{@code infra/deploy.sh} 가 이 결과의 {@code status} 를 보고 자동 롤백을 결정한다.
 * 규칙이 느슨하면 깨진 배포가 통과하고, 과하면 정상 배포가 롤백된다.
 * 그래서 네트워크 없이 규칙 자체를 고정한다.
 */
class HealthAggregatorTest {

	private static HealthTargets targets() {
		HealthTargets t = new HealthTargets();
		t.setFinancial("http://financial-service:8081/actuator/health");
		t.setScenario("http://scenario-service:8082/actuator/health");
		t.setNotification("http://notification-service:8083/actuator/health");
		t.setAi("http://ai-service:8000/health");
		return t;
	}

	/** 지정한 서비스만 DOWN, 나머지는 UP 인 Probe. */
	private static HealthProbe probeWithDown(String... downServices) {
		List<String> down = List.of(downServices);
		return (name, url) -> down.contains(name) ? ServiceHealth.DOWN : ServiceHealth.UP;
	}

	@Nested
	@DisplayName("전체 판정")
	class Overall {

		@Test
		@DisplayName("4개가 모두 UP 이면 status 는 UP")
		void allUp() {
			Map<String, String> result = new HealthAggregator(probeWithDown(), targets()).aggregate();

			assertThat(result.get("status")).isEqualTo("UP");
			assertThat(result)
					.containsEntry("financial", "UP")
					.containsEntry("scenario", "UP")
					.containsEntry("notification", "UP")
					.containsEntry("ai", "UP");
		}

		@Test
		@DisplayName("하나라도 DOWN 이면 status 는 DOWN — 부분 정상을 UP 으로 보고하지 않는다")
		void oneDownMakesOverallDown() {
			Map<String, String> result =
					new HealthAggregator(probeWithDown("scenario"), targets()).aggregate();

			assertThat(result.get("status")).isEqualTo("DOWN");
			assertThat(result.get("scenario")).isEqualTo("DOWN");
			// 나머지는 그대로 UP 이어야 한다 — 어디가 문제인지 배포 로그에서 보여야 한다
			assertThat(result.get("financial")).isEqualTo("UP");
		}

		@Test
		@DisplayName("ai-service 가 죽어도 배포는 실패로 판정한다")
		void aiDownAlsoFailsDeploy() {
			Map<String, String> result =
					new HealthAggregator(probeWithDown("ai"), targets()).aggregate();

			assertThat(result.get("status")).isEqualTo("DOWN");
		}

		@Test
		@DisplayName("응답 키 순서가 고정된다 — status 가 맨 앞")
		void keyOrderIsStable() {
			Map<String, String> result = new HealthAggregator(probeWithDown(), targets()).aggregate();

			assertThat(result.keySet())
					.containsExactly("status", "financial", "scenario", "notification", "ai");
		}
	}

	@Nested
	@DisplayName("응답 해석")
	class BodyParsing {

		@Test
		@DisplayName("Actuator 응답을 UP 으로 읽는다")
		void actuatorBody() {
			assertThat(ServiceHealth.fromHealthBody("{\"status\":\"UP\",\"groups\":[\"liveness\"]}"))
					.isEqualTo(ServiceHealth.UP);
		}

		@Test
		@DisplayName("FastAPI 응답을 UP 으로 읽는다 — 키 순서가 달라도 된다")
		void fastApiBody() {
			assertThat(ServiceHealth.fromHealthBody(
					"{\"service\":\"ai-service\",\"status\":\"UP\",\"checkedAt\":\"2026-08-31T17:00:00+09:00\"}"))
					.isEqualTo(ServiceHealth.UP);
		}

		@Test
		@DisplayName("DOWN 응답은 DOWN")
		void downBody() {
			assertThat(ServiceHealth.fromHealthBody("{\"status\":\"DOWN\"}"))
					.isEqualTo(ServiceHealth.DOWN);
		}

		@Test
		@DisplayName("응답이 없거나 비면 DOWN — 모르는 상태를 정상으로 넘기지 않는다")
		void unknownIsDown() {
			assertThat(ServiceHealth.fromHealthBody(null)).isEqualTo(ServiceHealth.DOWN);
			assertThat(ServiceHealth.fromHealthBody("")).isEqualTo(ServiceHealth.DOWN);
			assertThat(ServiceHealth.fromHealthBody("   ")).isEqualTo(ServiceHealth.DOWN);
		}

		@Test
		@DisplayName("HTML 오류 페이지 같은 엉뚱한 응답도 DOWN")
		void nonJsonIsDown() {
			assertThat(ServiceHealth.fromHealthBody("<html><body>502 Bad Gateway</body></html>"))
					.isEqualTo(ServiceHealth.DOWN);
		}
	}
}
