package com.ssafy.apseogage.financial.integration.infrastructure.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 외부 연동 설정 바인딩.
 *
 * <p>Adapter 선택은 {@link AdapterSelectionConfig} 가 한다.
 *
 * <p>{@code AccountTokens} 를 여기서 빈으로 만들지 않는다 — 계좌 토큰은 real 금융 Adapter
 * 에서만 필요한데, 항상 만들면 {@code ACCOUNT_TOKEN_SECRET} 이 없는 mock 환경과
 * 테스트가 기동에 실패한다. real 분기에서 검증과 함께 만든다.
 */
@Configuration
@EnableConfigurationProperties(IntegrationProperties.class)
public class IntegrationConfig {
}
