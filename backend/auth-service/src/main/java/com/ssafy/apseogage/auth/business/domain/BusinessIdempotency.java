package com.ssafy.apseogage.auth.business.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * BIZ-01 사업장 생성 중복 실행 방지.
 *
 * <p>{@code SignupIdempotency} 와 같은 모양이지만 합치지 않는다. 저쪽은 재시도에서
 * 비밀번호를 다시 검증하느라 {@code password_hash} 를 들고 있고 이쪽은 그럴 것이 없다.
 * 하나로 합치면 사업장 행에 쓰지 않는 컬럼이 {@code NOT NULL} 로 남는다.
 */
@Entity
@Table(name = "business_idempotency")
public class BusinessIdempotency {

	@Id
	@Column(name = "idempotency_key", nullable = false)
	private UUID idempotencyKey;

	@Column(name = "request_hash", nullable = false, length = 64)
	private String requestHash;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "business_id", nullable = false)
	private Business business;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected BusinessIdempotency() {
		// JPA
	}

	public static BusinessIdempotency record(
			UUID idempotencyKey, String requestHash, Business business, Instant createdAt) {
		BusinessIdempotency record = new BusinessIdempotency();
		record.idempotencyKey = Objects.requireNonNull(idempotencyKey, "idempotencyKey");
		record.requestHash = Objects.requireNonNull(requestHash, "requestHash");
		record.business = Objects.requireNonNull(business, "business");
		record.createdAt = Objects.requireNonNull(createdAt, "createdAt");
		return record;
	}

	public boolean hasRequestHash(String candidate) {
		return requestHash.equals(candidate);
	}

	public Business business() {
		return business;
	}
}
