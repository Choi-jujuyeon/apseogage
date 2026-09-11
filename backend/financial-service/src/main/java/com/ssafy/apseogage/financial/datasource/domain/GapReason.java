package com.ssafy.apseogage.financial.datasource.domain;

/**
 * {@code ds.md} {@code collectionGaps[].reason}.
 *
 * <h2>{@code NO_SOURCE_DATA} 가 여기 없다</h2>
 * 계약은 세 번째 사유로 {@code NO_SOURCE_DATA}(계좌 개설 전 구간)를 정의하지만,
 * <b>그것을 판정할 근거가 DB 에 없다.</b> {@code financial_account} 에 {@code opened_at}
 * 컬럼이 없고, {@code NormalizedAccount.openedAt} 은 Adapter 가 주지만 저장할 자리가 없다.
 *
 * <p>BE-003 은 마이그레이션을 만들지 않기로 했으므로({@code D-1}) 이 사유를 내지 않는다.
 * <b>없는 근거로 사유를 붙이지 않는다</b> — 개설 전인지 제공 한도인지 구분하지 못한 채
 * 아무 값이나 넣으면 화면이 사용자에게 틀린 이유를 설명한다.
 *
 * <p>BE-005 가 {@code opened_at} 을 저장하기로 하면 그때 이 enum 에 값을 더한다
 * (open-issues OI-029).
 */
public enum GapReason {

	/**
	 * 제공자가 그 기간을 주지 않는다.
	 *
	 * <p>유도: {@code [36개월 하한, collection_start_at)} — 요청 하한보다 늦게부터
	 * 자료가 시작하면 그 앞은 제공되지 않은 것이다.
	 */
	PROVIDER_LIMIT,

	/**
	 * 조회가 실패해 비었다.
	 *
	 * <p>유도: 실패한 {@code sync_job} 의 {@code range_start_at ~ range_end_at}.
	 *
	 * <p><b>거래가 없는 날과 구분한다</b> (연결 기준 §1). 정상 무거래를 실패로 보고하면
	 * 사용자가 있지도 않은 문제를 고치려 든다.
	 */
	CONNECTION_FAILED
}
