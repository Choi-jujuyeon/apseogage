package com.ssafy.apseogage.auth.auth.domain;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * CI 의 보호된 비교값 (NFR-032 · AUTH-09).
 *
 * <p>CI(연계정보)는 사람마다 고유하고 평생 바뀌지 않는다. 그래서 <b>CI 원문을 저장하지
 * 않는다.</b> "같은 사람인가"를 판정하는 데 필요한 것은 비교뿐이고, 비교는 이 값으로 된다.
 *
 * <p><b>평문 SHA-256 이 아니라 HMAC 인 이유</b>는 다른 곳에서 유출된 같은 CI 의 해시와
 * 대조되는 것을 막기 위해서다. pepper 가 서버에만 있으면 이 DB 의 값은 이 서비스 밖에서
 * 아무 의미가 없다 — CI 가 서비스 간 결합 키로 쓰이는 것을 끊는다.
 *
 * <p><b>BCrypt 가 아닌 이유</b>는 {@link SecretToken} 과 같다. 결정적이어야
 * {@code WHERE identity_hash = ?} 로 찾을 수 있다. BCrypt 는 Salt 때문에 같은 CI 가
 * 매번 다른 값이 되어 조회에 쓸 수 없다. 사전 공격 대상도 아니다 — 원문이 사용자가 고른
 * 문자열이 아니라 기관이 발급한 고정 길이 값이다.
 */
public record ProtectedCi(String value) {

	private static final String ALGORITHM = "HmacSHA256";

	/**
	 * @param ci PortOne 이 준 CI 원문. <b>이 메서드 밖으로 나가지 않게 한다</b>
	 * @param pepper 서버만 아는 키. 환경변수로만 들어온다 (CLAUDE.md §9)
	 */
	public static ProtectedCi of(String ci, String pepper) {
		if (ci == null || ci.isBlank()) {
			// 빈 CI 를 저장하면 서로 다른 사람이 같은 값으로 묶인다.
			throw new IllegalArgumentException("ci 가 비어 있다");
		}
		if (pepper == null || pepper.isBlank()) {
			// 호출자가 502 로 바꾼다. 보호 없이 저장하느니 기능을 멈춘다.
			throw new IllegalStateException("CI_HASH_SECRET 이 설정되지 않았다");
		}
		return new ProtectedCi(HexFormat.of().formatHex(hmac(ci, pepper)));
	}

	/** 두 보호값을 상수 시간으로 비교한다. {@code equals} 는 앞에서 다른 바이트를 만나면 끝난다. */
	public boolean matches(String otherHash) {
		if (otherHash == null) {
			return false;
		}
		return MessageDigest.isEqual(
				value.getBytes(StandardCharsets.UTF_8),
				otherHash.getBytes(StandardCharsets.UTF_8));
	}

	private static byte[] hmac(String ci, String pepper) {
		try {
			Mac mac = Mac.getInstance(ALGORITHM);
			mac.init(new SecretKeySpec(pepper.getBytes(StandardCharsets.UTF_8), ALGORITHM));
			return mac.doFinal(ci.getBytes(StandardCharsets.UTF_8));
		} catch (NoSuchAlgorithmException e) {
			// HmacSHA256 은 모든 JVM 이 제공한다 (JCA 표준).
			throw new IllegalStateException("HmacSHA256 을 쓸 수 없다", e);
		} catch (InvalidKeyException e) {
			throw new IllegalStateException("pepper 를 키로 쓸 수 없다", e);
		}
	}

	/** 보호값도 로그에 남기지 않는다. 같은 사람을 추적하는 데 그대로 쓸 수 있는 값이다. */
	@Override
	public String toString() {
		return "ProtectedCi[***]";
	}
}
