import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { PrototypeV7App } from './PrototypeV7App'
import { prototypeWindow } from '@/shared/lib/prototype-runtime'

beforeAll(() => {
  window.scrollTo = vi.fn()
})
afterEach(() => {
  cleanup()
  window.location.hash = ''
})
describe('S15P21A308-305 / FE-021 편집 세션', () => {
  it('히스토리를 보고 시뮬레이션 메뉴로 돌아오면 보관한 초안을 계속 편집한다', async () => {
    window.location.hash = 'sim-place'
    const user = userEvent.setup()
    render(<PrototypeV7App />)
    await user.click(screen.getAllByTitle('이 카드 고정')[0]!)
    await user.click(screen.getByRole('button', { name: '시뮬레이션 히스토리' }))
    await screen.findByRole('heading', { name: '시뮬레이션 히스토리', level: 1 })
    await user.click(screen.getByRole('button', { name: '시뮬레이션 돌려보기' }))
    expect(screen.getByTitle('고정 해제')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '초안 관리' })).toBeInTheDocument()
  })

  it('자동 배치를 켰다 끈 초안도 기간 단계 왕복 후 잠금을 잃지 않는다', async () => {
    window.location.hash = 'sim-pick'
    const user = userEvent.setup()
    render(<PrototypeV7App />)
    await user.click(screen.getByRole('button', { name: /2장으로 시작/ }))
    await user.click(screen.getAllByRole('button', { name: /알아서 정해주세요/ })[0]!)
    await user.click(screen.getAllByRole('button', { name: /알아서 정해주세요/ })[0]!)
    await user.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
    await user.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
    await user.click(screen.getAllByTitle('이 카드 고정')[0]!)
    await user.click(screen.getByRole('button', { name: /이전/ }))
    await user.click(screen.getByRole('button', { name: /이전/ }))
    await user.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
    await user.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
    expect(screen.getByTitle('고정 해제')).toBeInTheDocument()
  })

  it('대시보드 계획 수정은 다른 새 초안을 만드는 것으로 대체하지 않는다', async () => {
    window.location.hash = 'dash-plan'
    const user = userEvent.setup()
    render(<PrototypeV7App />)
    await user.click(screen.getByRole('button', { name: '계획 수정하기' }))
    expect(screen.getByRole('dialog', { name: '계획을 불러올 수 없어요' })).toBeInTheDocument()
    expect(screen.getByText(/예시 계획.*실제 저장한/)).toBeInTheDocument()
    expect(window.location.hash).toBe('#dash-plan')
  })

  it('잠금은 undo/redo에 포함되고 이전 단계 왕복 후에도 유지된다', async () => {
    window.location.hash = 'sim-place'
    const user = userEvent.setup()
    render(<PrototypeV7App />)
    await user.click(screen.getAllByTitle('이 카드 고정')[0]!)
    expect(screen.getByRole('button', { name: '되돌리기' })).toBeEnabled()
    await user.click(screen.getByRole('button', { name: '되돌리기' }))
    expect(screen.queryByTitle('고정 해제')).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '다시 실행' }))
    expect(screen.getByTitle('고정 해제')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /이전/ }))
    await user.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
    expect(screen.getByTitle('고정 해제')).toBeInTheDocument()
  })

  it('배치 메모는 번호가 겹치지 않고 화면을 벗어나면 사라진다', async () => {
    window.location.hash = 'sim-place'
    const user = userEvent.setup()
    render(<PrototypeV7App />)
    expect(screen.getByText(/배치 메모는.*화면/)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '지금 배치 저장' }))
    await user.click(screen.getByRole('button', { name: '지금 배치 저장' }))
    await user.click(screen.getByRole('button', { name: '배치 메모 1 삭제' }))
    await user.click(screen.getByRole('button', { name: '지금 배치 저장' }))
    expect(screen.getByRole('button', { name: '메모 3' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '메모 2' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /이전/ }))
    await user.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
    expect(screen.queryByRole('button', { name: '메모 2' })).not.toBeInTheDocument()
  })

  it('카드 금액은 현재 초안에만 보관하고 단계 왕복 후 소수 금액과 취소를 유지한다', async () => {
    window.location.hash = 'sim-pick'
    const user = userEvent.setup()
    const original = prototypeWindow.SIM_MONEY['직원 채용']
    render(<PrototypeV7App />)
    await user.click(screen.getAllByTitle('금액 고치기')[0]!)
    const input = screen.getByRole('textbox', { name: '직원 채용 금액 (만원)' })
    await user.clear(input)
    await user.type(input, '1.5{Enter}') // 부호는 받지 않는다 — 방향은 카드가 정한다 (FE-012)
    expect(screen.getByRole('button', { name: /-1.5만원/ })).toBeInTheDocument()
    expect(prototypeWindow.SIM_MONEY['직원 채용']).toBe(original)
    await user.click(screen.getByRole('button', { name: /2장으로 시작/ }))
    await user.click(screen.getByRole('button', { name: /이전/ }))
    expect(screen.getByRole('button', { name: /-1.5만원/ })).toBeInTheDocument()
    await user.click(screen.getAllByTitle('금액 고치기')[0]!)
    await user.clear(screen.getByRole('textbox', { name: '직원 채용 금액 (만원)' }))
    await user.type(screen.getByRole('textbox', { name: '직원 채용 금액 (만원)' }), '9{Escape}')
    expect(screen.getByRole('button', { name: /-1.5만원/ })).toBeInTheDocument()
  })

  it('이름 변경과 새 초안 확인을 제공하고 서버 임시 저장을 성공 처리하지 않는다', async () => {
    window.location.hash = 'sim-place'
    const user = userEvent.setup()
    render(<PrototypeV7App />)
    await user.click(screen.getAllByTitle('이 카드 고정')[0]!)
    await user.click(screen.getByRole('button', { name: '초안 관리' }))
    const dialog = screen.getByRole('dialog', { name: '현재 초안' })
    const name = within(dialog).getByRole('textbox', { name: '초안 이름' })
    expect(name).toHaveFocus()
    await user.clear(name)
    await user.type(name, '겨울 계획')
    await user.click(within(dialog).getByRole('button', { name: '이름 변경' }))
    expect(screen.getByText('겨울 계획')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '초안 관리' }))
    expect(screen.getByRole('button', { name: '서버에 임시 저장' })).toBeDisabled()
    expect(screen.getByText(/아직 서버 초안 저장에 연결되지/)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '새 초안 만들기' }))
    await user.click(screen.getByRole('button', { name: '계속 편집하기' }))
    expect(screen.getByTitle('고정 해제')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '초안 관리' }))
    await user.click(screen.getByRole('button', { name: '새 초안 만들기' }))
    await user.click(screen.getByRole('button', { name: '편집 내용 버리고 새로 만들기' }))
    expect(screen.getByRole('button', { name: /2장으로 시작/ })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /2장으로 시작/ }))
    await user.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
    await user.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
    expect(screen.queryByTitle('고정 해제')).not.toBeInTheDocument()
    expect(screen.queryByText('겨울 계획')).not.toBeInTheDocument()
  })

  it('수정한 초안이 있으면 새로고침/닫기에 유실 경고를 등록한다', async () => {
    window.location.hash = 'sim-place'
    const user = userEvent.setup()
    render(<PrototypeV7App />)
    await user.click(screen.getAllByTitle('이 카드 고정')[0]!)
    const event = new Event('beforeunload', { cancelable: true })
    fireEvent(window, event)
    expect(event.defaultPrevented).toBe(true)
  })
})
