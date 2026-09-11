package com.ssafy.apseogage.financial.datasource.application;

import com.ssafy.apseogage.financial.integration.domain.ProviderCode;
import com.ssafy.apseogage.financial.integration.domain.ProviderCredential;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 자격증명을 <b>사업장별로 나누지 않는</b> 임시 구현 — 시스템이 사업장 1개 전제다 (OI-033).
 *
 * <h2>이름이 제약을 말한다</h2>
 * 이전 이름({@code AdapterConfiguredCredentialResolver})은 "어디서 가져오는가" 를 말했다.
 * 그런데 <b>중요한 것은 그 결과가 무엇을 못 하는가</b>다 — 사업장을 구분하지 못한다.
 * BE-004 가 1원 인증을 실제로 실행하면서 그 제약의 무게가 달라졌으므로 이름을 바꿨다.
 *
 * <h2>다중 사업장이 되는 순간 무엇이 깨지는가</h2>
 * {@link ProviderCredential#none()} 을 돌려주면 {@code SsafyHeaderFactory} 가 설정된
 * {@code SsafyUserKeyProvider} 로 폴백한다. 즉 <b>모든 사업장의 제공자 호출이 같은 계정으로
 * 나간다.</b> 데이터 격리를 {@code businessId} 로 코드에서 막아도 소용없다 —
 * 두 번째 사업장이 DS-06 에서 첫 번째 사업장의 계좌 목록을 보고, 그 계좌로 1원 인증을
 * 시작하고, 연결까지 할 수 있다. <b>계좌 소유 확인의 의미가 사라진다.</b>
 *
 * <p>{@code MultiBusinessIsolationTest} 가 이 결함을 <b>현재 사실로</b> 단언한다.
 * OI-033 이 해소되면 그 단언이 뒤집힌다.
 *
 * <h2>해소되면 이 클래스 하나만 갈아끼운다</h2>
 * {@code FinancialAccountPort} 의 모든 메서드가 {@link ProviderCredential} 을 인자로 받고,
 * 호출부는 {@code ProviderAccountLocator.credentialFor} 하나만 거친다
 * ({@code ArchitectureRulesTest} 가 우회를 막는다). 그래서 바뀌는 것은 여기뿐이고
 * 포트 시그니처도 호출부도 그대로다.
 *
 * <p>필요한 것 세 가지는 OI-033 에 적혀 있다 — ① {@code businessId} → {@code businessPublicId}
 * 매핑(Gateway 헤더 한 칸이 가장 싸다) ② {@code SsafyMemberClient} 빈 노출
 * ③ Redis 캐시 {@code ssafy:userkey:{businessId}}. ①이 financial 밖 결정이라 막혀 있다.
 */
@Component
public class SingleTenantCredentialResolver implements ProviderCredentialResolver {

	private static final Logger log = LoggerFactory.getLogger(SingleTenantCredentialResolver.class);

	/**
	 * 이 구현이 사업장을 구분하지 못한다는 사실을 <b>값으로</b> 노출한다.
	 *
	 * <p>진단 로그와 {@code SingleTenantConstraintTest} 가 읽는다. 인터페이스가 아니라
	 * 구현에 두는 것은 의도다 — 사업장별 구현이 생기면 이 메서드가 없어지고,
	 * 그 테스트가 컴파일 단계에서 깨진다.
	 */
	public boolean singleTenant() {
		return true;
	}

	/**
	 * 기동 시 한 줄 남긴다.
	 *
	 * <p>운영 로그에 이 줄이 보이면 다중 사업장이 아니다. 코드를 읽지 않고도 확인할 수
	 * 있어야 한다 — 이 제약은 배포 형상의 문제이지 코드만의 문제가 아니기 때문이다.
	 */
	@PostConstruct
	void warnAboutTheConstraint() {
		log.warn("제공자 자격증명이 사업장별로 갈리지 않는다 (OI-033). "
				+ "이 상태에서 사업장을 2개 이상 운영하면 두 번째 사업장이 첫 번째의 계좌를 본다. "
				+ "데모·단일 사업장 전제에서만 쓴다");
	}

	@Override
	public ProviderCredential resolve(long businessId, ProviderCode provider) {
		// businessId 를 받지만 쓰지 않는다. 그것이 이 클래스의 제약이고,
		// 파라미터를 남겨 두는 것은 교체 시 시그니처가 바뀌지 않게 하기 위해서다.
		//
		// Mock 경로는 자격증명을 쓰지 않는다.
		// Real 경로는 빈 값을 받으면 SsafyHeaderFactory 가 설정된 userKey 로 폴백한다.
		return ProviderCredential.none();
	}
}
