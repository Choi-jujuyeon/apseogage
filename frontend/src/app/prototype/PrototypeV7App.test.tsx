import React from 'react'
import { act, cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { PrototypeV7App } from './PrototypeV7App'

const prototypeRoutes = [
  'intro',
  'login',
  'signup',
  'reset',
  'reset-sent',
  'reset-new',
  'guide',
  'connect',
  'connect-toss',
  'connect-fin',
  'connect-bank',
  'connect-card',
  'connect-delivery',
  'connect-done',
  'sync',
  'twin',
  'twin-review',
  'first',
  'first-flow',
  'first-anomaly',
  'month-detail',
  'sim-intro',
  'sim-pick',
  'sim-when',
  'sim-type',
  'sim-place',
  'sim-result',
  'sim-empty',
  'saved',
  'aichat',
  'dash-plan',
  'mypage',
] as const

beforeAll(() => {
  window.scrollTo = vi.fn()
})

afterEach(() => {
  cleanup()
  vi.useRealTimers()
  window.location.hash = ''
})

describe('PrototypeV7App', () => {
  it.each(['ai', 'ask'])('예전 자연어 #%s 주소는 기존 카드 선택 흐름으로 복구한다', async (route) => {
    window.location.hash = route
    const user = userEvent.setup()
    render(<PrototypeV7App />)

    await user.click(screen.getByRole('button', { name: /카드 고르러 가기/ }))
    expect(window.location.hash).toBe('#sim-pick')
    expect(screen.getByRole('button', { name: /2장으로 시작/ })).toBeInTheDocument()

    act(() => {
      window.location.hash = route
      window.dispatchEvent(new HashChangeEvent('hashchange'))
    })
    expect(window.location.hash).toBe('#sim-intro')
    expect(screen.getByRole('button', { name: /카드 고르러 가기/ })).toBeInTheDocument()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  })

  it('데이터 분석은 연결 전 가짜 진행이나 자동 완료를 표시하지 않는다', async () => {
    vi.useFakeTimers()
    window.location.hash = 'sync'
    render(<PrototypeV7App />)
    await act(async () => {
      await vi.advanceTimersByTimeAsync(12000)
    })
    expect(
      screen.getByRole('heading', { name: '가게 정보를 연결하면 분석을 시작해요' }),
    ).toBeInTheDocument()
    expect(screen.queryByRole('progressbar')).not.toBeInTheDocument()
    expect(screen.queryByText(/초 남음|곧 이동합니다/)).not.toBeInTheDocument()
    expect(window.location.hash).toBe('#sync')
  })

  it('원본과 같은 React 18.3.1 런타임을 사용한다', () => {
    expect(React.version).toBe('18.3.1')
  })

  it.each(prototypeRoutes)('#%s 화면을 독립적으로 렌더링한다', (route) => {
    vi.useFakeTimers()
    window.location.hash = route

    const result = render(<PrototypeV7App />)

    expect(result.container.firstElementChild).toBeInTheDocument()
  })

  it('로그인에서 회원가입 화면으로 이동한다', async () => {
    window.location.hash = 'login'
    const user = userEvent.setup()
    render(<PrototypeV7App />)

    await user.click(screen.getByRole('link', { name: '회원가입' }))

    expect(screen.getByText('회원가입', { selector: 'p' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /가입하고 시작하기/ })).toBeEnabled()
  })

  it('로그인 버튼으로 연결 안내 화면에 진입한다', async () => {
    window.location.hash = 'login'
    const user = userEvent.setup()
    render(<PrototypeV7App />)

    await user.click(screen.getByRole('button', { name: /^로그인/ }))

    expect(screen.getByRole('button', { name: /연결 시작하기/ })).toBeInTheDocument()
    expect(screen.getByText('매장 POS에 코드 한 번')).toBeInTheDocument()
  })

  it('POS 연결 안내의 원본 이미지 슬롯 3개를 구현체와 함께 표시한다', () => {
    window.location.hash = 'connect'
    render(<PrototypeV7App />)

    const slots = [...document.querySelectorAll('image-slot')]

    expect(customElements.get('image-slot')).toBeDefined()
    expect(slots).toHaveLength(3)
    expect(slots.map((slot) => slot.shadowRoot?.textContent)).toEqual([
      expect.stringContaining('토스 POS 설정 화면 캡처 (기타설정 → 서비스 연동)'),
      expect.stringContaining('서비스 연동 화면 캡처 ([서비스 코드로 연결] 버튼)'),
      expect.stringContaining('서비스 코드 입력 화면 캡처'),
    ])
  })

  it('카드 선택부터 배치 확정 후 명시적인 결과 예시 보기까지 이어진다', async () => {
    window.location.hash = 'sim-pick'
    const user = userEvent.setup()
    render(<PrototypeV7App />)

    await user.click(screen.getByRole('button', { name: /2장으로 시작/ }))
    expect(screen.getByText('언제부터 몇 달 하실 건지 정해주세요')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
    expect(screen.getByText('무엇을 먼저 챙길까요?')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
    expect(screen.getByText('카드를 옮기며 1년을 맞춰보세요')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /결과 보기/ }))
    expect(screen.getByText('이 배치로 결과를 볼까요?')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /이 배치로 확정/ }))
    expect(screen.getByText('아직 실제 계산에 연결되지 않았어요.')).toBeInTheDocument()
    expect(window.location.hash).toBe('#sim-place')
    await user.click(screen.getByRole('button', { name: '결과 예시 보기' }))
    expect(screen.getByText('시뮬레이션 예측 · 통장은 이렇게 흘러갈 것 같아요')).toBeInTheDocument()
  })

  it('해시 변경 시 해당 프로토타입 화면으로 이동한다', () => {
    window.location.hash = 'login'
    render(<PrototypeV7App />)

    act(() => {
      window.location.hash = 'sim-empty'
      window.dispatchEvent(new HashChangeEvent('hashchange'))
    })

    expect(screen.getByText('아직 분석할 결과가 없어요')).toBeInTheDocument()
  })

  it('결과 화면은 원본 구성을 유지하고 FE-009 그래프·표와 342 리포트를 함께 표시한다', async () => {
    window.location.hash = 'sim-result'
    const user = userEvent.setup()
    render(<PrototypeV7App />)

    expect(screen.getByText('시뮬레이션 예측 · 통장은 이렇게 흘러갈 것 같아요')).toBeInTheDocument()
    expect(screen.getByText('왜 이렇게 됐고, 어떻게 개선하면 좋을까?')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: '달마다 숫자로 보기' }))

    const table = screen.getByRole('region', { name: '월별 숫자 표 스크롤' })
    expect(table).toHaveTextContent('월별 순현금흐름 비교 · 단위 원')
    expect(table).toHaveTextContent('현재 계획')
    expect(table).toHaveTextContent('계획을 안 할 때')
    expect(table).toHaveTextContent('계획으로 달라지는 돈')
    expect(table).toHaveTextContent('작년 같은 달')
    expect(screen.getByRole('button', { name: '표 접기' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /이 계획을 목표로 저장/ })).toBeEnabled()
    expect(screen.getByText(/방금 편집한 배치의 계산 결과가 아닙니다/)).toBeInTheDocument()
    expect(screen.getByText('11월 25일에는 420만원까지 내려가요')).toBeInTheDocument()
    expect(screen.getByText('직원 채용을 12월로 옮기면')).toBeInTheDocument()
    expect(
      screen.getByText(/화면 확인용 예시이며, 실제로 계산한 결과가 아니에요/),
    ).toBeInTheDocument()
    expect(screen.getByText('계산에 사용한 자료와 조건 보기')).toBeInTheDocument()
    await user.click(screen.getAllByRole('button', { name: /배치 다시 하기/ })[0]!)
    expect(screen.getByText('카드를 옮기며 1년을 맞춰보세요')).toBeInTheDocument()
  })
})
