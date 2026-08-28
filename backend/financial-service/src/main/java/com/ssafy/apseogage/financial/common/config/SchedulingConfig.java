package com.ssafy.apseogage.financial.common.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Outbox 발행 스케줄러를 켠다.
 *
 * <p>테스트에서는 {@code apseogage.outbox.scheduler.enabled=false} 로 끈다 —
 * 스케줄러가 임의 시점에 돌면 "발행 전/후" 를 구분하는 검증이 흔들린다.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "apseogage.outbox.scheduler.enabled", havingValue = "true",
		matchIfMissing = true)
public class SchedulingConfig {
}
