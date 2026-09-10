package com.ssafy.apseogage.auth.auth.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class PasswordResetResponseTimingTest {

	@Test
	void padsFastResponseToConfiguredMinimum() {
		PasswordResetResponseTiming timing =
				new PasswordResetResponseTiming(Duration.ofMillis(20));

		long startedAt = timing.start();
		timing.pad(startedAt);

		assertThat(System.nanoTime() - startedAt)
				.isGreaterThanOrEqualTo(Duration.ofMillis(18).toNanos());
	}
}
