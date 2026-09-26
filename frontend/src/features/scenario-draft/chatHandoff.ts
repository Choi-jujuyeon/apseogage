/**
 * 챗봇 → 시뮬레이션 화면 핸드오프 (Spec 2026-09-27-chat-agent-and-area-insights 화면 4).
 *
 * 화면 메모리에만 둔다 — 저장소·서버에 남기지 않는다. 시뮬레이션 편집기가 한 번 읽고 비운다.
 * 이 값으로는 아무 요청도 보내지 않는다. 저장은 사장님이 "다음" 을 눌러야 한다 (FR-AI-020).
 */
export interface ChatHandoff {
  presetId: string | null
  title: string | null
  /** 원 */
  amount: number | null
  /** YYYY-MM */
  startMonth: string | null
  durationMonths: number | null
}

let pending: ChatHandoff | null = null

export function setChatHandoff(handoff: ChatHandoff): void {
  pending = { ...handoff }
}

/** 비우지 않고 본다. 렌더 중에 읽을 때 쓴다(StrictMode 가 초기화 함수를 두 번 불러도 같은 값). */
export function peekChatHandoff(): ChatHandoff | null {
  return pending
}

/** 읽고 비운다. 한 번만 소비된다. */
export function takeChatHandoff(): ChatHandoff | null {
  const handoff = pending
  pending = null
  return handoff
}
