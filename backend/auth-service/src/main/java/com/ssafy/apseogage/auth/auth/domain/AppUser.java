package com.ssafy.apseogage.auth.auth.domain;

import com.ssafy.apseogage.auth.common.api.PublicId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "app_user")
public class AppUser {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private UserStatus status;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@Column(name = "display_name", length = 100)
	private String displayName;

	@Column(name = "email", length = 255)
	private String email;

	@Column(name = "public_id", nullable = false, unique = true, length = PublicId.MAX_LENGTH)
	private String publicId;

	protected AppUser() {
		// JPA
	}

	/**
	 * 소셜 로그인으로 처음 들어온 사용자 (AUTH-04).
	 *
	 * <p>{@link #register} 와 달리 이메일이 없어도 된다. 제공자가 이메일 제공 동의를
	 * 받지 않았을 수 있고 계약도 {@code user.email} 에 {@code null} 을 허용한다.
	 * 자체 가입은 이메일 자체가 로그인 수단이라 계속 필수다.
	 */
	public static AppUser registerSocial(String email, String displayName, Instant now) {
		Objects.requireNonNull(displayName, "displayName");
		Objects.requireNonNull(now, "now");

		AppUser user = new AppUser();
		user.status = UserStatus.ACTIVE;
		user.createdAt = now;
		user.updatedAt = now;
		user.displayName = displayName;
		user.email = email;
		user.publicId = PublicId.generate(PublicId.Prefix.USER).value();
		return user;
	}

	public static AppUser register(String email, String displayName, Instant now) {
		Objects.requireNonNull(email, "email");
		Objects.requireNonNull(displayName, "displayName");
		Objects.requireNonNull(now, "now");

		AppUser user = new AppUser();
		user.status = UserStatus.ACTIVE;
		user.createdAt = now;
		user.updatedAt = now;
		user.displayName = displayName;
		user.email = email;
		user.publicId = PublicId.generate(PublicId.Prefix.USER).value();
		return user;
	}

	public PublicId publicId() {
		return PublicId.parse(PublicId.Prefix.USER, publicId);
	}

	/**
	 * 내부 PK.
	 *
	 * <p><b>공개 응답에 넣지 않는다</b> (공통규약 §5). 쓰는 곳은 내부 헤더
	 * {@code X-User-Id} 하나다 (§13.2) — 그 계약이 숫자 ID 를 요구하고, Gateway 는
	 * DB 가 없어 공개 ID 를 숫자로 바꿀 수 없다.
	 */
	public Long internalId() {
		return userId;
	}

	public String email() {
		return email;
	}

	public String displayName() {
		return displayName;
	}

	public UserStatus status() {
		return status;
	}
}
