package com.ssafy.apseogage.gateway.job;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.gateway.RedisTestSupport;
import com.ssafy.apseogage.gateway.common.event.EventEnvelope;
import com.ssafy.apseogage.gateway.common.event.Topics;
import com.ssafy.apseogage.gateway.job.application.SimulationJobAcceptor;
import com.ssafy.apseogage.gateway.job.domain.JobAcceptance;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Simulation Job 접수 경로 검증 (FR-JOB-003, FR-JOB-006, OQ-004).
 *
 * <p>확인하는 것:
 * <ul>
 *   <li>같은 idempotency key 는 <b>같은 jobId</b> 를 받는다 — 버튼을 두 번 눌러도 Job 은 하나
 *   <li>동시 요청에서도 하나만 발행된다 — {@code SET NX} 가 원자적이어야 한다
 *   <li>Edge 는 Kafka 로 넘길 뿐 시뮬레이션을 돌리지 않는다
 *   <li>idempotency key 에 businessId 가 들어간다 — 남의 Job 을 받으면 안 된다 (NFR-007)
 * </ul>
 *
 * <p>Redis 는 운영과 같은 이미지를 띄운다. 인메모리 대체품은 {@code SET NX} 와 TTL 동작이 달라
 * 이 검증이 의미를 잃는다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({RedisTestSupport.class, SimulationJobAcceptanceTest.RecordingSenderConfig.class})
class SimulationJobAcceptanceTest {

	private static final long BUSINESS_ID = 77L;
	private static final long STORE_ID = 42L;
	private static final long SCENARIO_VERSION_ID = 9L;

	@Autowired
	private SimulationJobAcceptor acceptor;

	@Autowired
	private RecordingSender sender;

	@Autowired
	private StringRedisTemplate redis;

	@BeforeEach
	void reset() {
		sender.sent.clear();
		redis.getConnectionFactory().getConnection().serverCommands().flushAll();
	}

	@Nested
	@DisplayName("FR-JOB-006 — 멱등 접수")
	class Idempotency {

		@Test
		@DisplayName("같은 idempotency key 는 같은 jobId 를 받고 Kafka 로는 한 번만 나간다")
		void sameKeySameJobId() {
			JobAcceptance first = acceptor.accept(
					BUSINESS_ID, STORE_ID, SCENARIO_VERSION_ID, "key-1");
			JobAcceptance second = acceptor.accept(
					BUSINESS_ID, STORE_ID, SCENARIO_VERSION_ID, "key-1");

			assertThat(first.newlyAccepted()).isTrue();
			assertThat(second.newlyAccepted()).isFalse();
			assertThat(second.jobId())
					.as("버튼을 두 번 누르면 결과가 두 개 생기고 어느 쪽이 맞는지 알 수 없게 된다")
					.isEqualTo(first.jobId());

			assertThat(sender.sent)
					.as("두 번째 요청으로 이벤트가 또 나가면 Scenario 가 두 번 계산한다")
					.hasSize(1);
		}

		@Test
		@DisplayName("키가 다르면 별개의 Job 이다")
		void differentKeysDifferentJobs() {
			JobAcceptance a = acceptor.accept(BUSINESS_ID, STORE_ID, SCENARIO_VERSION_ID, "key-a");
			JobAcceptance b = acceptor.accept(BUSINESS_ID, STORE_ID, SCENARIO_VERSION_ID, "key-b");

			assertThat(a.jobId()).isNotEqualTo(b.jobId());
			assertThat(sender.sent).hasSize(2);
		}

		@Test
		@DisplayName("사업자가 다르면 같은 키여도 별개다 — 남의 Job 을 받으면 안 된다 (NFR-007)")
		void keyIsScopedByBusiness() {
			JobAcceptance mine = acceptor.accept(77L, STORE_ID, SCENARIO_VERSION_ID, "same-key");
			JobAcceptance other = acceptor.accept(88L, STORE_ID, SCENARIO_VERSION_ID, "same-key");

			assertThat(other.jobId()).isNotEqualTo(mine.jobId());
			assertThat(other.newlyAccepted()).isTrue();
		}

		@Test
		@DisplayName("동시에 같은 키로 들어와도 Job 은 하나다")
		void concurrentSameKeyProducesOneJob() throws Exception {
			int threads = 8;
			ExecutorService pool = Executors.newFixedThreadPool(threads);
			try {
				AtomicInteger accepted = new AtomicInteger();
				List<Callable<UUID>> tasks = new ArrayList<>();
				for (int i = 0; i < threads; i++) {
					tasks.add(() -> {
						JobAcceptance r = acceptor.accept(
								BUSINESS_ID, STORE_ID, SCENARIO_VERSION_ID, "race-key");
						if (r.newlyAccepted()) {
							accepted.incrementAndGet();
						}
						return r.jobId();
					});
				}

				List<UUID> ids = new ArrayList<>();
				for (Future<UUID> f : pool.invokeAll(tasks)) {
					ids.add(f.get());
				}

				assertThat(accepted.get())
						.as("'조회하고 없으면 저장' 이면 동시 요청에서 둘 다 통과한다. SET NX 여야 한다")
						.isEqualTo(1);
				assertThat(ids).as("모두 같은 jobId 를 받아야 한다").containsOnly(ids.get(0));
				assertThat(sender.sent).hasSize(1);
			} finally {
				pool.shutdownNow();
			}
		}
	}

	@Nested
	@DisplayName("FR-JOB-003 — Edge 는 계산하지 않는다")
	class EdgeDoesNotCompute {

		@Test
		@DisplayName("SIMULATION_JOB_REQUESTED 로 넘기고 jobId 를 즉시 돌려준다")
		void publishesRequestAndReturnsJobId() {
			JobAcceptance r = acceptor.accept(
					BUSINESS_ID, STORE_ID, SCENARIO_VERSION_ID, "key-x");

			assertThat(sender.sent).hasSize(1);
			EventEnvelope envelope = sender.sent.get(0);

			assertThat(envelope.eventType()).isEqualTo(Topics.SIMULATION_JOB_REQUESTED);
			assertThat(envelope.businessId()).isEqualTo(BUSINESS_ID);
			assertThat(envelope.kafkaKey())
					.as("Key 가 businessId 여야 같은 사업자의 요청 순서가 보장된다")
					.isEqualTo(Long.toString(BUSINESS_ID));

			@SuppressWarnings("unchecked")
			Map<String, Object> payload = (Map<String, Object>) envelope.payload();
			assertThat(payload.get("jobId")).isEqualTo(r.jobId().toString());
			assertThat(payload.get("storeId"))
					.as("기획서 §77 — 시뮬레이션은 매장 단위다")
					.isEqualTo(STORE_ID);
			assertThat(payload.get("scenarioVersionId")).isEqualTo(SCENARIO_VERSION_ID);
		}

		@Test
		@DisplayName("jobId 는 Edge 가 미리 발급한다 — Scenario 를 기다리지 않는다")
		void jobIdIsIssuedUpFront() {
			// Scenario 가 Job 을 만들 때까지 기다리면 202 를 즉시 돌려줄 수 없다.
			// Edge 가 먼저 발급하고 그 값을 이벤트에 실어 보낸다.
			JobAcceptance r = acceptor.accept(BUSINESS_ID, STORE_ID, SCENARIO_VERSION_ID, "key-y");

			assertThat(r.jobId()).isNotNull();
			assertThat(sender.sent.get(0).payload().toString()).contains(r.jobId().toString());
		}
	}

	// ────────────────────────────────────────────────────────

	static class RecordingSender implements SimulationJobAcceptor.JobRequestSender {

		final List<EventEnvelope> sent = java.util.Collections.synchronizedList(new ArrayList<>());

		@Override
		public void send(EventEnvelope envelope) {
			sent.add(envelope);
		}
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class RecordingSenderConfig {

		@Bean
		@Primary
		RecordingSender recordingSender() {
			return new RecordingSender();
		}
	}
}
