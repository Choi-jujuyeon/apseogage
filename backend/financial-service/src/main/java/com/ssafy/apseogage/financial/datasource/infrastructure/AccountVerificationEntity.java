package com.ssafy.apseogage.financial.datasource.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * {@code financial.account_verification} 한 행 — 계좌 소유 확인 기록.
 *
 * <h2>BE-003 은 이 행을 만들지 않는다</h2>
 * 발급은 {@code DS-07}·{@code DS-08}(BE-004)이 한다. 여기서는 <b>읽고, 한 번 소비</b>할
 * 뿐이다. 그래서 소비 외의 상태 변경 메서드를 두지 않았다.
 *
 * <h2>계좌번호 원문 필드가 없다</h2>
 * {@code account_number_masked} 와 {@code account_identity_hash}(정규화 계좌값의 서버
 * HMAC)만 매핑한다. 이 두 값으로 "같은 계좌인가" 를 판정할 수 있으므로 원문이 필요 없고,
 * 필요 없는 값을 들고 있으면 새는 경로만 생긴다 (NFR-006, NFR-008).
 *
 * <h2>소비는 엔티티가 아니라 조건부 UPDATE 로 한다</h2>
 * {@code used_at} 을 여기서 setter 로 바꾸면 읽기와 쓰기 사이에 다른 트랜잭션이 끼어들 수
 * 있다 — 같은 검증 ID 로 동시 요청 2건이 오면 <b>둘 다 성공</b>한다. 그래서 소비는
 * {@link AccountVerificationRepository#consume} 의 단일 조건부 UPDATE 가 맡는다.
 */
@Entity
@Table(name = "account_verification")
public class AccountVerificationEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "account_verification_id", nullable = false)
	private Long accountVerificationId;

	@Column(name = "business_id", nullable = false)
	private long businessId;

	@Column(name = "store_id")
	private Long storeId;

	@Column(name = "public_id", nullable = false, length = 40)
	private String publicId;

	/** 신청 사용자. DS-02·DS-04 가 "같은 사용자인가" 를 이 값으로 본다. */
	@Column(name = "requested_by_user_id", nullable = false)
	private long requestedByUserId;

	/** 연결에 소비되면 채워진다. 그 전에는 null 이다. */
	@Column(name = "data_source_id")
	private Long dataSourceId;

	@Column(name = "financial_account_id")
	private Long financialAccountId;

	/** {@code PENDING / VERIFIED / FAILED / EXPIRED}. */
	@Column(name = "verification_status", nullable = false, length = 20)
	private String verificationStatus;

	@Column(name = "verification_method", nullable = false, length = 30)
	private String verificationMethod;

	@Column(name = "provider", nullable = false, length = 50)
	private String provider;

	@Column(name = "adapter_mode", nullable = false, length = 10)
	private String adapterMode;

	@Column(name = "bank_code", length = 50)
	private String bankCode;

	@Column(name = "account_number_masked", nullable = false, length = 100)
	private String accountNumberMasked;

	/** 정규화한 provider/은행/계좌 식별값의 서버 HMAC. 계좌번호 원문이 아니다. */
	@Column(name = "account_identity_hash", nullable = false, length = 255)
	private String accountIdentityHash;

	@Column(name = "attempt_count", nullable = false)
	private int attemptCount;

	@Column(name = "max_attempts", nullable = false)
	private int maxAttempts;

	@Column(name = "requested_at", nullable = false)
	private Instant requestedAt;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@Column(name = "verified_at")
	private Instant verifiedAt;

	/** 일회 소비 표시. {@code null} 이어야 연결에 쓸 수 있다. */
	@Column(name = "used_at")
	private Instant usedAt;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected AccountVerificationEntity() {
	}

	public Long accountVerificationId() {
		return accountVerificationId;
	}

	public long businessId() {
		return businessId;
	}

	public Long storeId() {
		return storeId;
	}

	public String publicId() {
		return publicId;
	}

	public long requestedByUserId() {
		return requestedByUserId;
	}

	public Long dataSourceId() {
		return dataSourceId;
	}

	public String verificationStatus() {
		return verificationStatus;
	}

	public String provider() {
		return provider;
	}

	public String adapterMode() {
		return adapterMode;
	}

	public String accountNumberMasked() {
		return accountNumberMasked;
	}

	public String accountIdentityHash() {
		return accountIdentityHash;
	}

	public Instant expiresAt() {
		return expiresAt;
	}

	public Instant usedAt() {
		return usedAt;
	}
}
