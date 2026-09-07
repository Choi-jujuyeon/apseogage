package com.ssafy.apseogage.gateway.job.infrastructure;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * {@code idempotency key -> jobId} 매핑 (OQ-004).
 *
 * <p>Redis 에 둔다. Edge 는 {@code simulation} 스키마에 쓰지 않는다 —
 * 그 스키마의 주인은 Scenario 다 (CLAUDE.md §6).
 *
 * <p><b>Redis 는 휘발성이다.</b> 여기서 매핑이 사라지면 같은 키가 새 Job 으로 접수된다.
 * 그래서 최종 방어선은 {@code simulation.simulation_job.idempotency_key} 의 UNIQUE 제약이고,
 * Redis 는 그 앞단에서 대부분을 걸러내는 빠른 경로다.
 */
@Component
public class JobIdempotencyStore {

	private static final String PREFIX = "job:idem:";

	/**
	 * 매핑 보관 기간.
	 *
	 * <p>영원히 두면 Redis 가 계속 커진다. 사용자가 같은 요청을 다시 보낼 만한 시간
	 * (재시도·새로고침·네트워크 오류)을 덮으면 충분하다.
	 */
	private static final Duration TTL = Duration.ofHours(24);

	private final StringRedisTemplate redis;

	public JobIdempotencyStore(StringRedisTemplate redis) {
		this.redis = redis;
	}

	/**
	 * 이 키로 Job 을 예약한다.
	 *
	 * <p>{@code SET NX} 라 <b>원자적</b>이다. "조회하고 없으면 저장" 으로 하면
	 * 동시에 두 요청이 들어왔을 때 둘 다 통과해 Job 이 두 개 생긴다.
	 *
	 * @return 예약에 성공하면 {@code true}, 이미 다른 jobId 가 잡고 있으면 {@code false}
	 */
	public boolean reserve(long businessId, String idempotencyKey, UUID jobId) {
		Boolean set = redis.opsForValue()
				.setIfAbsent(key(businessId, idempotencyKey), jobId.toString(), TTL);
		return Boolean.TRUE.equals(set);
	}

	/** 이미 접수된 jobId 를 찾는다. */
	public Optional<UUID> find(long businessId, String idempotencyKey) {
		String v = redis.opsForValue().get(key(businessId, idempotencyKey));
		return Optional.ofNullable(v).map(UUID::fromString);
	}

	/**
	 * businessId 를 키에 넣는다.
	 *
	 * <p>넣지 않으면 다른 사업자가 우연히 같은 idempotency key 를 보냈을 때
	 * 남의 Job 을 돌려받는다. 권한 경계가 키에 들어가야 한다 (NFR-007).
	 */
	private static String key(long businessId, String idempotencyKey) {
		return PREFIX + businessId + ":" + idempotencyKey;
	}
}
