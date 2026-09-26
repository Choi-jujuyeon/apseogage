import { useEffect, useRef, useState } from 'react'
import { A } from '@/shared/lib/prototype-runtime'
import { PrototypeAiChat } from './PrototypeAiChat'
import './chatLauncher.css'

/**
 * 떠다니는 챗봇 — 오른쪽 아래 마스코트 버튼과 오른쪽 패널 (Spec 2026-09-27-chat-launcher-and-sim-autopilot 2).
 *
 * <p><b>대화는 패널이 들고 있다.</b> 한 번 연 뒤로는 닫아도 챗봇을 내리지 않고 숨기기만 한다 — 닫았다
 * 열어도, 화면을 옮겨도 대화가 남는다. 사라지는 때는 새로고침·로그아웃·사용자나 가게가 바뀔 때다
 * (FR-AI-021). 가게·사용자 전환은 `useAiChat` 이 스스로 비우고, 로그아웃은 셸이 이 컴포넌트를 내린다.
 *
 * <p><b>화면을 막지 않는다.</b> 모달이 아닌 옆 패널이라 뒤 화면을 그대로 쓰고 스크롤할 수 있다.
 * 처음 열기 전에는 챗봇을 올리지 않는다 — 열지도 않았는데 질문 기준을 조회하지 않는다.
 *
 * @param visible 이 화면에 떠 있어도 되는가. 로그인·온보딩 화면에서는 false
 * @param open    패널이 열려 있는가
 */
export function ChatLauncher({
  visible,
  open,
  onOpen,
  onClose,
}: {
  visible: boolean
  open: boolean
  onOpen: () => void
  onClose: () => void
}) {
  const [started, setStarted] = useState(open)
  if (open && !started) setStarted(true)
  const shown = visible && open
  const panelRef = useRef<HTMLElement>(null)
  const launcherRef = useRef<HTMLButtonElement>(null)
  const wasShown = useRef(shown)

  useEffect(() => {
    const panel = panelRef.current
    if (panel) panel.inert = !shown
    if (shown && !wasShown.current) panel?.focus({ preventScroll: true })
    // 패널 안에 있던 포커스를 버튼으로 돌려준다. 뒤 화면을 보던 사람의 포커스는 건드리지 않는다.
    if (!shown && wasShown.current) {
      const active = document.activeElement
      if (!active || active === document.body || panel?.contains(active))
        launcherRef.current?.focus()
    }
    wasShown.current = shown
  }, [shown])

  useEffect(() => {
    if (!shown) return
    const onKey = (event: KeyboardEvent) => {
      if (event.key !== 'Escape' || event.defaultPrevented) return
      // 뒤 화면의 대화상자에서 누른 Esc 는 그 대화상자의 것이다.
      const active = document.activeElement
      if (active && active !== document.body && !panelRef.current?.contains(active)) return
      onClose()
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [shown, onClose])

  return (
    <>
      {visible && !open && (
        <button
          ref={launcherRef}
          type="button"
          className="lfchat-launcher"
          aria-label="AI에게 물어보기"
          aria-haspopup="dialog"
          onClick={onOpen}
        >
          <span className="lfchat-launcher-face">
            <img src={A('mascot-chat.png')} alt="" width={64} height={64} />
          </span>
          <span className="lfchat-launcher-badge" aria-hidden="true">
            AI
          </span>
          <span className="lfchat-launcher-tip" aria-hidden="true">
            AI에게 물어보기
          </span>
        </button>
      )}
      {started && (
        <section
          ref={panelRef}
          className="lfchat-panel"
          data-open={shown}
          role="dialog"
          aria-modal="false"
          aria-label="앞서가게 AI"
          aria-hidden={!shown}
          tabIndex={-1}
        >
          <header className="lfchat-panel-head">
            <span className="lfchat-panel-avatar">
              <img src={A('mascot-chat.png')} alt="" width={36} height={36} />
            </span>
            <span className="lfchat-panel-title">
              <strong>앞서가게 AI</strong>
              <span>내 가게 자료로 답해요</span>
            </span>
            <button
              type="button"
              className="lfchat-panel-close"
              aria-label="AI 대화 닫기"
              onClick={onClose}
            >
              <span aria-hidden="true">×</span>
            </button>
          </header>
          <div className="lfchat-panel-body">
            <PrototypeAiChat active={shown} onOpenSimulation={onClose} />
          </div>
        </section>
      )}
    </>
  )
}
