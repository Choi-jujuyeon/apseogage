package com.ssafy.apseogage.gateway.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.gateway.common.config.ClockConfig;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class GatewayJwtConfigurationTest {

	private static KeyPair keyPair;

	@BeforeAll
	static void generateKey() throws Exception {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		keyPair = generator.generateKeyPair();
	}

	@Test
	void registersVerifierFromPublicKeyOnly() {
		context(publicKey(keyPair)).run(context -> assertThat(context)
				.hasNotFailed()
				.hasSingleBean(GatewayJwtVerifier.class));
	}

	@Test
	void rejectsMissingPublicKey() {
		context("").run(context -> assertThat(context.getStartupFailure())
				.hasRootCauseMessage("JWT_PUBLIC_KEY_BASE64 is required"));
	}

	@Test
	void rejectsPrivateKeyInPublicKeySetting() {
		context(privateKey(keyPair)).run(context -> assertThat(context.getStartupFailure())
				.hasRootCauseMessage("JWT_PUBLIC_KEY_BASE64 must be base64-encoded PEM"));
	}

	@Test
	void canDisableJwtConfigurationForIsolatedTests() {
		new ApplicationContextRunner()
				.withUserConfiguration(ClockConfig.class, GatewayJwtConfiguration.class)
				.withPropertyValues("apseogage.gateway.jwt.enabled=false")
				.run(context -> assertThat(context)
						.hasNotFailed()
						.doesNotHaveBean(GatewayJwtVerifier.class));
	}

	private static ApplicationContextRunner context(String publicKey) {
		return new ApplicationContextRunner()
				.withUserConfiguration(ClockConfig.class, GatewayJwtConfiguration.class)
				.withPropertyValues("apseogage.gateway.jwt.public-key-base64=" + publicKey);
	}

	private static String publicKey(KeyPair pair) {
		return base64Pem("PUBLIC KEY", pair.getPublic().getEncoded());
	}

	private static String privateKey(KeyPair pair) {
		return base64Pem("PRIVATE KEY", pair.getPrivate().getEncoded());
	}

	private static String base64Pem(String type, byte[] der) {
		String body = Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(der);
		String pem = "-----BEGIN " + type + "-----\n"
				+ body
				+ "\n-----END " + type + "-----\n";
		return Base64.getEncoder().encodeToString(pem.getBytes(StandardCharsets.US_ASCII));
	}
}
