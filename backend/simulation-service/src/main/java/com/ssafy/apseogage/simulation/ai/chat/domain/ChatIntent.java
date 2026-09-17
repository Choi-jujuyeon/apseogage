package com.ssafy.apseogage.simulation.ai.chat.domain;

/**
 * 답변의 종류 ({@code S15P21A308-453}).
 *
 * <p><b>왜 필요한가.</b> 챗봇이 답변을 한 종류만 만들 줄 알았다 — 조회한 수치로
 * 문장을 만들고 교차검증하는 것. 그래서 조회할 것이 없는 입력("안녕")이 수치 0개로
 * 끝나 "지금은 답변을 만들 수 없습니다" 만 남았다. 버그가 아니라 그 길이 없었다.
 *
 * <p><b>{@link #SMALL_TALK}·{@link #CAPABILITY} 는 숫자를 담지 않는다.</b> 그것이
 * 이 두 종류의 정의이자 안전장치다 — 금액을 말할 수 없으므로 금융 판단을 할 수 없다
 * (CLAUDE.md §7). 데이터 답변이 "숫자가 확정 수치와 다르면 폐기" 라면, 이쪽은
 * "숫자가 하나라도 있으면 폐기" 다. 판정 방향이 반대다.
 *
 * <p><b>애매하면 {@link #DATA} 다.</b> 분류를 틀렸을 때 손해가 비대칭이다 —
 * DATA 로 잘못 가면 지금까지의 동작과 같아 잃을 것이 없지만, 반대로 잘못 가면
 * 근거 없이 "안전합니다" 를 말하게 된다. 모르는 값도 DATA 로 떨어뜨린다.
 */
public enum ChatIntent {

	/** 가게·계획·상권 수치가 필요한 질문. 기본값이다. */
	DATA,

	/** 인사·감사처럼 답할 수치가 아예 없는 말. */
	SMALL_TALK,

	/** 무엇을 물어볼 수 있는지 묻는 말. 답은 {@code capabilities[]} 가 갖고 있다. */
	CAPABILITY,

	/** 이 서비스가 다룰 수 없는 것 (세무 상담·법률·타 업체). {@code 422} 로 끝난다. */
	OUT_OF_SCOPE;

	/** 근거 데이터 없이 답하는 종류인가. */
	public boolean conversational() {
		return this == SMALL_TALK || this == CAPABILITY;
	}

	/**
	 * 모르는 값을 {@link #DATA} 로 떨어뜨린다.
	 *
	 * <p>AI Service 가 새 값을 보내거나 오타를 내도 답변이 실패하지 않는다.
	 * 가장 안전한 쪽으로 기운다.
	 */
	public static ChatIntent parse(String raw) {
		if (raw == null || raw.isBlank()) {
			return DATA;
		}
		for (ChatIntent intent : values()) {
			if (intent.name().equalsIgnoreCase(raw.trim())) {
				return intent;
			}
		}
		return DATA;
	}
}
