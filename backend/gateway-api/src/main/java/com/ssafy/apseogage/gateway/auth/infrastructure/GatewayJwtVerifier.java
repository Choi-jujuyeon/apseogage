package com.ssafy.apseogage.gateway.auth.infrastructure;

import com.ssafy.apseogage.gateway.common.api.PublicId;
import com.ssafy.apseogage.gateway.common.error.BusinessException;
import com.ssafy.apseogage.gateway.common.error.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import java.security.PublicKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.util.Date;
import java.util.Objects;

/** Auth가 RS256으로 발급한 Access Token을 공개키로만 검증한다. */
public class GatewayJwtVerifier {

	private final PublicKey publicKey;
	private final Clock clock;

	public GatewayJwtVerifier(PublicKey publicKey, Clock clock) {
		this.publicKey = Objects.requireNonNull(publicKey, "publicKey");
		this.clock = Objects.requireNonNull(clock, "clock");
		if (!"RSA".equalsIgnoreCase(publicKey.getAlgorithm())) {
			throw new IllegalArgumentException("JWT public key algorithm must be RSA");
		}
		if (!(publicKey instanceof RSAPublicKey rsaPublicKey)
				|| rsaPublicKey.getModulus().bitLength() < 2048) {
			throw new IllegalArgumentException("JWT RSA public key must be at least 2048 bits");
		}
	}

	public PublicId parseUserId(String token) {
		try {
			Jws<Claims> signedClaims = Jwts.parser()
					.verifyWith(publicKey)
					.clock(() -> Date.from(clock.instant()))
					.build()
					.parseSignedClaims(token);
			if (!Jwts.SIG.RS256.getId().equals(signedClaims.getHeader().getAlgorithm())) {
				throw new BusinessException(ErrorCode.UNAUTHORIZED);
			}

			Claims claims = signedClaims.getPayload();
			if (claims.getIssuedAt() == null || claims.getExpiration() == null) {
				throw new BusinessException(ErrorCode.UNAUTHORIZED);
			}
			if (!clock.instant().isBefore(claims.getExpiration().toInstant())) {
				throw new BusinessException(ErrorCode.ACCESS_TOKEN_EXPIRED);
			}
			return PublicId.parse(PublicId.Prefix.USER, claims.getSubject());
		} catch (ExpiredJwtException e) {
			throw new BusinessException(ErrorCode.ACCESS_TOKEN_EXPIRED);
		} catch (JwtException | IllegalArgumentException e) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
	}
}
