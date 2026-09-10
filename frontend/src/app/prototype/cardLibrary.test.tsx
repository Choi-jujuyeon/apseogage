import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { PrototypeV7App } from './PrototypeV7App'

beforeAll(() => {
  window.scrollTo = vi.fn()
})
afterEach(() => {
  cleanup()
  window.location.hash = ''
})

const openPick = () => {
  window.location.hash = 'sim-pick'
  render(<PrototypeV7App />)
  return userEvent.setup()
}
const amountInput = () => screen.getByRole('textbox', { name: '직원 채용 금액 (만원)' })

describe('S15P21A308-302 / FE-012 카드 라이브러리', () => {
  it('전체 탭이 있고, 매장 업종(카페) 카드가 공통 카드와 함께 보인다 (FR-SCN-025)', async () => {
    const user = openPick()
    await user.click(screen.getByRole('button', { name: /^전체/ }))
    expect(screen.getAllByText('직원 채용').length).toBeGreaterThan(0)
    expect(screen.getByText('원두 거래처 변경')).toBeInTheDocument()
    expect(screen.queryByText('오븐 교체')).not.toBeInTheDocument()
  })

  it('한 번에 나가는 돈은 "한 번", 매달은 "매월" 로 표시하고 절감은 양수다', async () => {
    const user = openPick()
    await user.click(screen.getByRole('button', { name: /^매장 · 설비/ }))
    expect(screen.getByRole('button', { name: /한 번.*-500만원/ })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /^자금 · 고정비/ }))
    expect(screen.getByRole('button', { name: /매월.*\+20만원/ })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /^인력/ }))
    expect(screen.getByRole('button', { name: /매월.*-280만원/ })).toBeInTheDocument()
  })

  it('금액 입력은 부호를 받지 않고, 빈 값은 — 로 남아 다시 고칠 수 있다 (완료 기준 1·3)', async () => {
    const user = openPick()
    await user.click(screen.getAllByTitle('금액 고치기')[0]!)
    await user.clear(amountInput())
    await user.type(amountInput(), '-280{Enter}')
    expect(screen.getByRole('alert')).toBeInTheDocument()
    expect(amountInput()).toBeInTheDocument()

    await user.clear(amountInput())
    await user.type(amountInput(), '{Enter}')
    expect(screen.queryByRole('textbox', { name: '직원 채용 금액 (만원)' })).not.toBeInTheDocument()
    const cleared = screen.getAllByTitle('금액 고치기')[0]!
    expect(cleared).toHaveTextContent('—')

    await user.click(cleared)
    await user.type(amountInput(), '1.5{Enter}')
    expect(screen.getByRole('button', { name: /-1.5만원/ })).toBeInTheDocument()
  })

  it('카드를 직접 만들면 분류 제안을 받고, AI 가 없으면 추정 분류로 표시하며 금액을 채우지 않는다', async () => {
    const user = openPick()
    await user.click(screen.getByRole('button', { name: /^직접 입력/ }))
    await user.type(
      screen.getByPlaceholderText('무엇을 하실 건가요? (예: 커피 트럭 운영)'),
      '인스타 광고{Enter}',
    )
    expect(await screen.findByText('추정 분류 · 판매 · 마케팅')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /매월.*—/ })).toBeInTheDocument()
    // 금액을 넣기 전에는 다음 단계로 가지 않는다 — 가정값(-150만원 폴백)으로 대체하지 않는다 (FR-SCN-004)
    const next = screen.getByRole('button', { name: /금액을 입력해주세요 \(1장\)/ })
    expect(next).toBeDisabled()
    await user.click(screen.getByTitle('금액 고치기'))
    await user.type(screen.getByRole('textbox', { name: '인스타 광고 금액 (만원)' }), '30{Enter}')
    expect(screen.getByRole('button', { name: /-30만원/ })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /3장으로 시작/ })).toBeEnabled()
  })
})
