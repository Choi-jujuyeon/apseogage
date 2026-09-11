package com.ssafy.apseogage.financial.datasource.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.financial.PostgresTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * ⚠ <b>이 테스트는 제약이 그대로 있음을 단언한다</b> — 기능이 아니라 한계를 고정한다 (OI-033).
 *
 * <p>{@link MultiBusinessIsolationTest} 가 "결과가 어떻게 새는가" 를 본다면, 여기는
 * <b>어떤 구현이 꽂혀 있는가</b>를 본다. 둘을 나눈 이유는 깨지는 방식이 다르기 때문이다 —
 * 사업장별 자격증명이 생기면 여기는 <b>컴파일 단계</b>에서 깨지고
 * ({@code singleTenant()} 가 사라지므로), 그쪽은 단언에서 깨진다.
 *
 * <h2>OI-033 이 해소되면</h2>
 * 이 파일을 <b>지운다.</b> 남겨 두면 "사업장 1개 전제" 를 계속 요구하는 셈이 된다.
 * 지우는 행위 자체가 "제약이 풀렸다" 는 기록이 되도록 커밋 메시지에 근거를 남긴다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestSupport.class)
class SingleTenantConstraintTest {

	@Autowired
	private ProviderCredentialResolver resolver;

	@Test
	@DisplayName("[제약] 지금 꽂힌 자격증명 구현은 사업장을 구분하지 못한다")
	void activeResolverIsSingleTenant() {
		assertThat(resolver)
				.as("""
						자격증명 구현이 바뀌었다. OI-033 이 해소된 것이라면 이 테스트를 지우고 \
						MultiBusinessIsolationTest 의 단언을 뒤집어라. \
						해소되지 않았는데 바뀐 것이라면, 새 구현도 사업장을 구분하는지 확인하라.""")
				.isInstanceOf(SingleTenantCredentialResolver.class);

		assertThat(((SingleTenantCredentialResolver) resolver).singleTenant()).isTrue();
	}

	@Test
	@DisplayName("[제약] 구현이 하나뿐이다 — 조용히 두 개가 공존하지 않는다")
	void exactlyOneResolverIsWired() {
		// 사업장별 구현을 추가하면서 옛 구현을 지우지 않으면 어느 쪽이 뽑히는지가
		// 빈 이름 순서에 달리게 된다. 주입이 성공했다는 것 자체가 하나뿐이라는 뜻이다
		// (둘이면 NoUniqueBeanDefinitionException 으로 컨텍스트가 뜨지 않는다).
		assertThat(resolver).isNotNull();
	}
}
