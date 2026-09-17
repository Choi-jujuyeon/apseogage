import { cleanup, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { PreviewBalanceTable } from '@/shared/ui/PreviewBalanceTable'
import { renderPrototype } from './renderPrototype'

beforeAll(() => {
  window.scrollTo = vi.fn()
})
afterEach(() => {
  cleanup()
  window.location.hash = ''
})

describe('S15P21A308-358 / FE-018-1 핵심 흐름 접근성', () => {
  it('잔액 0원 미만과 양수지만 목표 미달인 달을 문구로 구분한다', () => {
    render(
      <PreviewBalanceTable
        months={['9월', '10월', '11월']}
        balances={[-10, 10, 30]}
        targets={[20, 20, 20]}
        keepMode
      />,
    )
    const rows = screen.getAllByRole('row')
    expect(rows[1]).toHaveTextContent('0원 미만')
    expect(rows[2]).toHaveTextContent('목표 미달')
    expect(rows[3]).toHaveTextContent('목표 이상')
  })
  it('키보드로 카드를 고정하고 해제하며 나비효과 창을 열지 않는다', async () => {
    window.location.hash = 'sim-place'
    const user = userEvent.setup()
    renderPrototype()
    const lock = screen.getAllByTitle('이 카드 고정')[0]!
    lock.focus()
    await user.keyboard('{Enter}')
    expect(screen.getByTitle('고정 해제')).toHaveAttribute('aria-pressed', 'true')
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    await user.keyboard(' ')
    expect(screen.queryByTitle('고정 해제')).not.toBeInTheDocument()
  })

  it('나비효과 모달은 포커스를 가두고 Escape 후 열었던 버튼으로 돌려준다', async () => {
    window.location.hash = 'sim-place'
    const user = userEvent.setup()
    renderPrototype()
    const opener = screen.getAllByTitle('눌러서 나비효과 고치기')[0]!
    opener.focus()
    await user.keyboard('{Enter}')
    const dialog = screen.getByRole('dialog', { name: /직원 채용.*따라오는 일/ })
    expect(dialog).toContainElement(document.activeElement as HTMLElement)
    for (let i = 0; i < 18; i++) await user.tab()
    expect(dialog).toContainElement(document.activeElement as HTMLElement)
    await user.keyboard('{Escape}')
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(opener).toHaveFocus()
  })

  it('유형 비율을 키보드로 바꾸고 한계값에서 감소를 막는다', async () => {
    window.location.hash = 'sim-type'
    const user = userEvent.setup()
    renderPrototype()
    const decrease = screen.getByRole('button', { name: '남겨둘 비율 줄이기' })
    decrease.focus()
    await user.keyboard('{Enter}{Enter}{Enter}{Enter}')
    expect(decrease).toBeDisabled()
    expect(screen.getByRole('button', { name: '지키기형' })).toHaveAttribute('aria-pressed', 'true')
    const info = screen.getByRole('button', { name: '이 금액은 어떻게 나왔나요?' })
    await user.click(info)
    expect(screen.getByRole('dialog', { name: '이 금액은 어떻게 나왔나요?' })).toBeInTheDocument()
    await user.keyboard('{Escape}')
    expect(info).toHaveFocus()
  })

  it('나비효과 비율을 연속 입력해도 같은 버튼에 포커스를 유지한다', async () => {
    window.location.hash = 'sim-place'
    const user = userEvent.setup()
    renderPrototype()
    await user.click(screen.getAllByTitle('눌러서 나비효과 고치기')[0]!)
    // 합산된 비율은 확인해야 들어간다 (BR-042). 확정한 15% 에서 두 번 올린다.
    await user.click(screen.getByRole('button', { name: '합계 15% 넣기' }))
    const more = screen.getByRole('button', { name: '매출 효과 비율 늘리기' })
    more.focus()
    await user.keyboard('{Enter}{Enter}')
    expect(more).toHaveFocus()
    // 비율은 직접 입력 칸이다 (FR-SCN-014). 값이 text content 가 아니라 입력값으로 보인다.
    expect(screen.getByLabelText('매출 효과 비율 (%)')).toHaveDisplayValue('17')
  })

  it('배치를 방향키로 옮기고 되돌리며 잠긴 카드는 이동하지 않는다', async () => {
    window.location.hash = 'sim-place'
    const user = userEvent.setup()
    renderPrototype()
    const card = screen.getByRole('button', { name: /직원 채용.*배치.*11월/ })
    card.focus()
    await user.keyboard('{ArrowRight}')
    expect(card).toHaveAccessibleName(/12월/)
    await user.click(screen.getByRole('button', { name: '되돌리기' }))
    expect(card).toHaveAccessibleName(/11월/)
    await user.click(screen.getAllByTitle('이 카드 고정')[0]!)
    card.focus()
    await user.keyboard('{ArrowRight}')
    expect(card).toHaveAccessibleName(/11월.*고정/)
  })

  it('줄이 달라지는 배치를 방향키로 연속 이동해도 해당 카드에 포커스가 남는다', async () => {
    window.location.hash = 'sim-place'
    const user = userEvent.setup()
    renderPrototype()
    screen.getByRole('button', { name: /직원 채용.*배치.*11월/ }).focus()
    await user.keyboard('{ArrowRight}{ArrowRight}{ArrowRight}')
    expect(screen.getByRole('button', { name: /직원 채용.*배치.*2월/ })).toHaveFocus()
  })

  it('배치 차트의 모든 월 금액과 목표 미달 여부를 표로 읽는다', async () => {
    window.location.hash = 'sim-place'
    const user = userEvent.setup()
    renderPrototype()
    await user.click(screen.getByText('월별 금액 표 보기'))
    const table = screen.getByRole('table', { name: '예시 월별 예상 월말 잔액 · 단위 만원' })
    expect(within(table).getAllByRole('row')).toHaveLength(13)
    expect(within(table).getAllByText('목표 이상')).toHaveLength(12)
    expect(within(table).getByRole('columnheader', { name: '예상 월말 잔액' })).toBeInTheDocument()
  })

  it('이동 한계에 도달한 뒤 다른 조작을 해도 포커스를 빼앗지 않는다', async () => {
    window.location.hash = 'sim-place'
    const user = userEvent.setup()
    renderPrototype()
    screen.getByRole('button', { name: /직원 채용.*배치.*11월/ }).focus()
    await user.keyboard('{ArrowLeft}{ArrowLeft}{ArrowLeft}')
    const lock = screen.getAllByTitle('이 카드 고정')[0]!
    await user.click(lock)
    expect(lock).toHaveFocus()
  })
})
