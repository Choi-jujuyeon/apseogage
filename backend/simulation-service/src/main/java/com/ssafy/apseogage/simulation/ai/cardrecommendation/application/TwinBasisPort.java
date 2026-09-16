package com.ssafy.apseogage.simulation.ai.cardrecommendation.application;

import com.ssafy.apseogage.simulation.ai.cardrecommendation.domain.RecommendationBasis;
import java.util.List;
import java.util.Optional;

/**
 * 요청한 Twin 버전이 이 매장의 접근 가능한 버전인지 확인하고 관찰 라벨을 꺼낸다.
 *
 * <p><b>구현체가 아직 없다.</b> 불변식 경로 {@code GET /internal/twins/{businessId}/versions/
 * {twinVersion}}({@code FIN-I01})을 쓸 예정인데, 그 계약의 {@code 소비} 항목이
 * "Simulation/Optimization Job 시작 시 1회" 로 적혀 있다. {@code CARD-10} 은 Job 이 아닌
 * <b>동기 보조 요청</b>이라 소비 범위 확장 여부를 Financial 담당과 확인해야 한다
 * (Spec 남은 확인 §1).
 *
 * <p><b>확인 전에는 결선하지 않는다.</b> 억지로 재사용하거나 임의 Snapshot 을 대입하면
 * "권한이 확인된 매장 맥락"({@code FR-SCN-029})이라는 전제가 깨지고, 응답의
 * {@code context} 가 근거 없는 시점을 가리키게 된다.
 *
 * <p>구현체가 없으면 서비스는 <b>AI 를 부르지 않고</b> {@code UNAVAILABLE} 로 응답하며
 * {@code context} 를 {@code null} 로 둔다 (Spec 설계 9).
 */
public interface TwinBasisPort {

	/** 확인된 근거 시점. 이 매장의 버전이 아니면 비어 있다. */
	Optional<RecommendationBasis> verify(long storeId, int twinVersion);

	/**
	 * Twin 에서 뽑은 <b>숫자 없는</b> 관찰 라벨.
	 *
	 * <p>{@code HAS_SETTLEMENT_FLOW} 처럼 집합만 돌려준다. 금액·건수·날짜를 돌려주지
	 * 않는다 — 프롬프트에 숫자를 넣지 않는 것이 이 기능의 전제다 (Spec 설계 1·2).
	 */
	List<String> facts(long storeId, int twinVersion);
}
