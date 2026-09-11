package com.ssafy.apseogage.financial.datasource.application;

import com.ssafy.apseogage.financial.integration.domain.ProviderCode;
import com.ssafy.apseogage.financial.integration.domain.ProviderCredential;
import org.springframework.stereotype.Component;

/**
 * 현재 자격증명 공급 — <b>Adapter 설정에 맡긴다</b>.
 *
 * <h2>왜 아직 사업장별이 아닌가</h2>
 * OI-005 Q1 은 D(저장하지 않고 Redis 캐시 + 계정 API 재획득)로, OI-018 은
 * {@code userId = {businessPublicId}@apseogage.local} 로 확정됐다. 그런데 그 형태를
 * 여기서 만들 수 없다 — <b>Financial 은 사업장의 공개 ID 를 모른다.</b>
 * Gateway 가 {@code X-Business-Id} 로 넘기는 것은 <b>내부 숫자 ID</b> 이고,
 * {@code core.business} 는 Auth 소유라 우리가 읽지 않는다 (CLAUDE.md §6).
 *
 * <p>그래서 지금은 {@link ProviderCredential#none()} 을 돌려준다. 빈 값이면
 * {@code SsafyHeaderFactory} 가 <b>설정된 {@code SsafyUserKeyProvider} 로 폴백</b>하므로
 * 동작은 지금까지와 정확히 같다 — 사용자 1명 전제(OI-005 안 A)다.
 *
 * <p><b>이것은 임시 구현이지만 거짓말은 하지 않는다.</b> 사업장별인 척하지 않고,
 * "설정에 맡긴다" 를 이름과 주석으로 드러낸다. 다중 사업장이 되는 순간 두 번째 사업장이
 * 첫 번째의 계좌를 보게 되므로, 그 전에 아래를 해결해야 한다.
 *
 * <h2>D 를 완성하려면 무엇이 필요한가 (open-issues OI-033)</h2>
 * <ol>
 *   <li>{@code businessId}(숫자) → {@code businessPublicId} 매핑. Gateway 가 헤더로 하나 더
 *       넘기거나, Internal REST 로 Auth 에 묻거나, Financial 이 사본을 갖는다</li>
 *   <li>{@code SsafyMemberClient} 를 빈으로 노출 (지금은 {@code AdapterSelectionConfig}
 *       안에서만 만들어진다)</li>
 *   <li>Redis 캐시 {@code ssafy:userkey:{businessId}}</li>
 * </ol>
 * 셋 다 이 구현 하나만 갈아 끼우면 되고 포트 시그니처는 바뀌지 않는다.
 */
@Component
public class AdapterConfiguredCredentialResolver implements ProviderCredentialResolver {

	@Override
	public ProviderCredential resolve(long businessId, ProviderCode provider) {
		// Mock 경로는 자격증명을 쓰지 않는다.
		// Real 경로는 빈 값을 받으면 SsafyHeaderFactory 가 설정된 userKey 로 폴백한다.
		return ProviderCredential.none();
	}
}
