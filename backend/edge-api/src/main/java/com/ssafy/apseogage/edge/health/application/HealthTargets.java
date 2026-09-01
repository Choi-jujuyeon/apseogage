package com.ssafy.apseogage.edge.health.application;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Health 를 확인할 하위 서비스의 **전체 Health URL**.
 *
 * <p>경로까지 설정에 둔다. Spring 3개는 /actuator/health 지만
 * ai-service 는 FastAPI 라 /health 다. 코드가 경로를 조립하면 이 차이를 흡수하지 못한다.
 *
 * <p>호스트명을 코드에 박지 않는다. 컨테이너에서는 compose 서비스명(financial-service)이지만
 * 로컬 IDE 에서는 localhost 다. 프로파일별 yml 이 정한다.
 *
 * <p>ai-service 를 포함한다. AI 는 숫자를 계산하지 않지만(CLAUDE.md §7) 죽으면 설명 생성이
 * 실패하므로 배포 판정 대상이다.
 */
@ConfigurationProperties(prefix = "apseogage.health")
public class HealthTargets {

	private String financial = "";
	private String scenario = "";
	private String notification = "";
	private String ai = "";

	/** 순서 고정 — 응답 키 순서가 흔들리면 로그 비교가 어렵다. */
	public Map<String, String> asMap() {
		Map<String, String> map = new LinkedHashMap<>();
		map.put("financial", financial);
		map.put("scenario", scenario);
		map.put("notification", notification);
		map.put("ai", ai);
		return map;
	}

	public String getFinancial() {
		return financial;
	}

	public void setFinancial(String financial) {
		this.financial = financial;
	}

	public String getScenario() {
		return scenario;
	}

	public void setScenario(String scenario) {
		this.scenario = scenario;
	}

	public String getNotification() {
		return notification;
	}

	public void setNotification(String notification) {
		this.notification = notification;
	}

	public String getAi() {
		return ai;
	}

	public void setAi(String ai) {
		this.ai = ai;
	}
}
