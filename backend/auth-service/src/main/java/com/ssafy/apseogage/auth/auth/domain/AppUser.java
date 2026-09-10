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
