package com.ssafy.apseogage.edge;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * 통합 테스트용 PostgreSQL.
 *
 * <p>JPA 가 classpath 에 올라오면서 @SpringBootTest 에 실제 DataSource 가 필요해졌다.
 * H2 로 대체하지 않는다 — PostgreSQL 과 동작이 달라 검증이 무의미해진다.
 *
 * <p>운영과 같은 이미지·인코딩·타임존을 쓴다.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestSupport {

	@Bean
	@ServiceConnection
	@SuppressWarnings("resource")
	PostgreSQLContainer<?> postgresContainer() {
		return new PostgreSQLContainer<>("postgres:17.11")
				.withDatabaseName("apseogage_test")
				.withUsername("test")
				.withPassword("test")
				.withEnv("TZ", "Asia/Seoul")
				.withCommand("postgres", "-c", "timezone=Asia/Seoul")
				.withInitScript("db/init-test-schema.sql");
	}

	/**
	 * Job 접수의 idempotency 매핑용 (OQ-004).
	 *
	 * <p>운영과 같은 이미지를 쓴다. 인메모리 대체품은 TTL·SET NX 동작이 달라
	 * "동시 요청에서 하나만 통과" 를 검증할 수 없다.
	 */
	@Bean
	@ServiceConnection(name = "redis")
	@SuppressWarnings("resource")
	GenericContainer<?> redisContainer() {
		return new GenericContainer<>("redis:7.4.11").withExposedPorts(6379);
	}
}
