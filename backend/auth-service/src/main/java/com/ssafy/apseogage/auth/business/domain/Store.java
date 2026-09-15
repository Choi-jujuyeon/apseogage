package com.ssafy.apseogage.auth.business.domain;

import com.ssafy.apseogage.auth.common.api.PublicId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * 매장 (BIZ-04 의 {@code primaryStoreId} · AUTH-I01 의 {@code storeIds}).
 *
 * <p><b>읽기만 한다.</b> 매장 등록은 이 작업 범위가 아니다 — BIZ-01 은 사업장만 만들고
 * 계약도 {@code primaryStoreId} 에 {@code null}(미등록)을 허용한다. 팩토리를 두지 않는 것은
 * 쓰지 않을 생성 경로를 미리 만들지 않기 위해서다.
 */
@Entity
@Table(name = "store")
public class Store {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "store_id", nullable = false)
	private Long storeId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "business_id", nullable = false)
	private Business business;

	@Column(name = "name", nullable = false, length = 100)
	private String name;

	@Column(name = "status", nullable = false, length = 20)
	private String status;

	@Column(name = "is_primary", nullable = false)
	private boolean primary;

	@Column(name = "public_id", nullable = false, unique = true, length = PublicId.MAX_LENGTH)
	private String publicId;

	protected Store() {
		// JPA
	}

	public PublicId publicId() {
		return PublicId.parse(PublicId.Prefix.STORE, publicId);
	}

	public Business business() {
		return business;
	}

	public boolean isPrimary() {
		return primary;
	}

	public Long internalId() { return storeId; }

	public boolean isActive() { return "ACTIVE".equals(status); }
}
