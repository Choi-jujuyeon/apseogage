package com.ssafy.apseogage.gateway.auth.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.util.Base64;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 환경변수의 base64(PEM) RSA 공개키로 Gateway 검증기를 등록한다. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(GatewayJwtProperties.class)
@ConditionalOnProperty(
		prefix = "apseogage.gateway.jwt",
		name = "enabled",
		havingValue = "true",
		matchIfMissing = true)
public class GatewayJwtConfiguration {

	@Bean
	public GatewayJwtVerifier gatewayJwtVerifier(
			GatewayJwtProperties properties, Clock clock) {
		try {
			KeyFactory keyFactory = KeyFactory.getInstance("RSA");
			PublicKey publicKey = keyFactory.generatePublic(new X509EncodedKeySpec(
					decodePem(properties.publicKeyBase64())));
			return new GatewayJwtVerifier(publicKey, clock);
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("JWT RSA public key configuration is invalid", e);
		}
	}

	private static byte[] decodePem(String base64Pem) {
		if (base64Pem == null || base64Pem.isBlank()) {
			throw new IllegalStateException("JWT_PUBLIC_KEY_BASE64 is required");
		}

		try {
			String pem = new String(
					Base64.getDecoder().decode(base64Pem.trim()), StandardCharsets.US_ASCII);
			String begin = "-----BEGIN PUBLIC KEY-----";
			String end = "-----END PUBLIC KEY-----";
			if (!pem.contains(begin) || !pem.contains(end)) {
				throw new IllegalStateException(
						"JWT_PUBLIC_KEY_BASE64 must be base64-encoded PEM");
			}
			String body = pem.replace(begin, "")
					.replace(end, "")
					.replaceAll("\\s", "");
			return Base64.getDecoder().decode(body);
		} catch (IllegalArgumentException e) {
			throw new IllegalStateException("JWT_PUBLIC_KEY_BASE64 is not valid Base64", e);
		}
	}
}
