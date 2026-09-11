package com.ssafy.apseogage.financial.datasource.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.financial.PostgresTestSupport;
import com.ssafy.apseogage.financial.integration.domain.ProviderCode;
import com.ssafy.apseogage.financial.integration.domain.ProviderCredential;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * ⚠ <b>이 테스트는 정상 동작이 아니라 현재 결함을 단언한다</b> (OI-033).
 *
 * <h2>읽는 법 — 통과한다고 안전한 것이 아니다</h2>
 * 아래 단언들은 "서로 다른 사업장이 <b>같은</b> 제공자 자격증명으로 나간다" 를 확인한다.
 * 그것이 지금의 사실이고, 동시에 <b>고쳐야 할 결함</b>이다. 초록불은 "제약이 그대로 있다"
 * 는 뜻이지 "격리가 된다" 는 뜻이 아니다.
 *
 * <h2>무엇이 깨지는가</h2>
 * 제공자 호출이 모두 같은 계정으로 나가므로, 사업장을 2개 이상 운영하면
 * <b>두 번째 사업장이 DS-06 에서 첫 번째 사업장의 계좌 목록을 본다.</b> 그 계좌로 1원
 * 인증을 시작하고 연결까지 할 수 있다. 데이터 격리를 {@code businessId} 로 코드에서
 * 막아도 소용없다 — 막히는 것은 우리 DB 이고, 새는 것은 제공자 쪽이다.
 *
 * <h2>OI-033 이 해소되면 이 파일을 어떻게 고치는가</h2>
 * <ol>
 *   <li>{@code isEqualTo} → {@code isNotEqualTo} 로 <b>단언을 뒤집는다</b></li>
 *   <li>클래스 이름은 그대로 둔다 — 그때부터 진짜 격리 테스트가 된다</li>
 *   <li>이 주석 블록을 지우고 "사업장별 자격증명" 설명으로 바꾼다</li>
 * </ol>
 * 단언을 뒤집기 전까지는 이 테스트가 <b>다중 사업장을 켜지 못하게 막는 표지</b>다.
 * {@code SingleTenantConstraintTest} 가 같은 제약을 구현 타입 쪽에서 잡는다.
 *
 * <p>제공자 쪽에서 실제로 남의 계좌가 보인다는 <b>사실 자체</b>는 여기서 확인할 수 없다 —
 * 실호출이 필요하고 그것은 {@code ssafyPoc} 태스크로만 돈다. 여기서 고정하는 것은
 * "우리 코드가 사업장을 구분하지 않는다" 까지다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestSupport.class)
class MultiBusinessIsolationTest {

	private static final long FIRST_BUSINESS = 1001L;
	private static final long SECOND_BUSINESS = 2002L;

	@Autowired
	private ProviderCredentialResolver resolver;

	@Autowired
	private ProviderAccountLocator locator;

	@Test
	@DisplayName("[현재 결함] 서로 다른 사업장이 같은 자격증명을 받는다")
	void differentBusinessesShareOneCredential() {
		ProviderCredential first = resolver.resolve(FIRST_BUSINESS, ProviderCode.SSAFY_FINANCE);
		ProviderCredential second = resolver.resolve(SECOND_BUSINESS, ProviderCode.SSAFY_FINANCE);

		// OI-033 이 해소되면 이 줄을 isNotEqualTo 로 뒤집는다.
		assertThat(first)
				.as("사업장별 자격증명이 생겼다면 이 테스트를 뒤집어야 한다 (OI-033)")
				.isEqualTo(second);
	}

	@Test
	@DisplayName("[현재 결함] locator 를 거쳐도 사업장이 구분되지 않는다")
	void locatorDoesNotSeparateBusinessesEither() {
		// 호출부가 resolver 를 직접 잡지 않고 locator 를 거치게 해 두었는데(교체 지점을
		// 하나로 묶기 위해), 그 경유 자체가 격리를 만들어 주지는 않는다.
		assertThat(locator.credentialFor(FIRST_BUSINESS, ProviderCode.SSAFY_FINANCE))
				.isEqualTo(locator.credentialFor(SECOND_BUSINESS, ProviderCode.SSAFY_FINANCE));
	}

	@Test
	@DisplayName("[현재 결함] 자격증명이 비어 있다 — Adapter 설정값으로 폴백한다는 뜻이다")
	void credentialIsEmptySoTheAdapterFallsBack() {
		// ProviderCredential.none() 이면 SsafyHeaderFactory 가 설정된 SsafyUserKeyProvider
		// 로 폴백한다. 즉 "사업장별 키가 없다" 가 아니라 "전부 한 사람 키로 나간다" 다.
		assertThat(resolver.resolve(FIRST_BUSINESS, ProviderCode.SSAFY_FINANCE).userKey().isBlank())
				.as("자격증명이 채워지기 시작했다면 OI-033 이 해소된 것이다. 이 테스트를 갱신하라")
				.isTrue();
	}
}
