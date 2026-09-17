import { cleanup, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { prototypeWindow } from '@/shared/lib/prototype-runtime'
import { confirmMergedRipples, renderPrototype } from './renderPrototype'

beforeEach(() => {
  window.scrollTo = vi.fn()
  window.location.hash = 'sim-place'
})
afterEach(() => {
  cleanup()
  window.location.hash = ''
})

/** 나비효과 모달을 열고 매출 효과 비율 칸을 돌려준다. */
async function openRipple(user: ReturnType<typeof userEvent.setup>) {
  await user.click(screen.getAllByTitle('눌러서 나비효과 고치기')[0]!)
  return screen.getByLabelText('매출 효과 비율 (%)')
}

const resultCta = () => screen.getByRole('button', { name: /결과 보기/ })

it('합산된 비율은 확인 전까지 비어 있고 근거를 펼쳐 보여준다 (BR-042)', async () => {
  const user = userEvent.setup()
  renderPrototype()

  // 합산 대상이라 실행부터 막혀 있다 — 확인 없이 15% 가 적용되지 않는다.
  expect(resultCta()).toBeDisabled()

  const pct = await openRipple(user)
  expect(pct).toHaveDisplayValue('')
  const dialog = screen.getByRole('dialog')
  expect(dialog).toHaveTextContent('매출이 올라요 +12%')
  expect(dialog).toHaveTextContent('일이 나뉘어 영업시간을 늘릴 수 있어요 +3%')

  await user.click(screen.getByRole('button', { name: '합계 15% 넣기' }))
  expect(pct).toHaveDisplayValue('15')
})

it('합산을 모두 확정하면 실행이 풀린다', async () => {
  const user = userEvent.setup()
  renderPrototype()
  expect(resultCta()).toBeDisabled()

  await confirmMergedRipples(user)
  expect(resultCta()).toBeEnabled()
})

it('미연동 배치 확정은 실제 결과로 이동하지 않고 명시적인 예시 이동을 제공한다', async () => {
  const user = userEvent.setup()
  renderPrototype()
  await confirmMergedRipples(user)

  await user.click(resultCta())
  await user.click(screen.getByRole('button', { name: '이 배치로 확정' }))
  expect(window.location.hash).toBe('#sim-place')
  expect(screen.getByText(/아직 실제 계산에 연결되지 않았어요/)).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: '결과 예시 보기' }))
  expect(window.location.hash).toBe('#sim-result')
})

it('켠 카드의 비율이 비어 있으면 실행을 막고 이유를 말한다 (FR-SCN-014)', async () => {
  const user = userEvent.setup()
  renderPrototype()
  await confirmMergedRipples(user)

  await user.clear(await openRipple(user))
  await user.click(screen.getByRole('button', { name: /시뮬레이션에 적용하기/ }))

  expect(resultCta()).toBeDisabled()
  expect(screen.getByText(/값을 입력해 주세요/)).toBeInTheDocument()
})

it('비운 비율을 다시 채우면 실행이 풀린다', async () => {
  const user = userEvent.setup()
  renderPrototype()
  await confirmMergedRipples(user)

  await user.clear(await openRipple(user))
  await user.click(screen.getByRole('button', { name: /시뮬레이션에 적용하기/ }))
  expect(resultCta()).toBeDisabled()

  await user.type(await openRipple(user), '12')
  await user.click(screen.getByRole('button', { name: /시뮬레이션에 적용하기/ }))
  expect(resultCta()).toBeEnabled()
})

it('0 으로 확정한 비율은 미입력과 달리 막지 않는다', async () => {
  const user = userEvent.setup()
  renderPrototype()
  await confirmMergedRipples(user)

  const pct = await openRipple(user)
  await user.clear(pct)
  await user.type(pct, '0')
  await user.click(screen.getByRole('button', { name: /시뮬레이션에 적용하기/ }))

  expect(resultCta()).toBeEnabled()
})

it('적용하지 않은 카드는 비율이 비어 있어도 막지 않는다 (FR-SCN-020)', async () => {
  const user = userEvent.setup()
  renderPrototype()
  await confirmMergedRipples(user)

  await user.clear(await openRipple(user))
  await user.click(screen.getByRole('button', { name: '적용 안 하기' }))

  expect(resultCta()).toBeEnabled()
})

it('효과를 껐다 켜면 비율이 복원된다 (FR-SCN-020)', async () => {
  const user = userEvent.setup()
  renderPrototype()
  await confirmMergedRipples(user)

  const pct = await openRipple(user)
  await user.clear(pct)
  await user.type(pct, '23')
  await user.click(screen.getByRole('button', { name: '적용 안 하기' }))

  // 껐다고 입력을 버리지 않는다 — 다시 켜면 그대로여야 한다.
  expect(await openRipple(user)).toHaveDisplayValue('23')
  await user.click(screen.getByRole('button', { name: /시뮬레이션에 적용하기/ }))
  expect(resultCta()).toBeEnabled()
})

it('행이 하나인 쪽은 합산이 아니므로 기본값을 그대로 쓴다 (BR-042)', () => {
  renderPrototype()
  const alba = prototypeWindow.ripAgg('알바 채용')

  // 매출 쪽은 '피크타임 매출이 올라요' 하나뿐이다 — 합칠 것이 없으니 확인받을 것도 없다.
  expect(alba.up.merged).toBe(false)
  expect(alba.up.pct).toBe(6)

  // 지출 쪽은 재료비 2% 와 교육 2% 가 겹친다 — 합계는 제안으로만 둔다.
  expect(alba.down.merged).toBe(true)
  expect(alba.down.pct).toBeNull()
  expect(alba.down.suggested).toBe(4)
})

it('효과가 없는 카드는 합산 대상이 아니다', () => {
  renderPrototype()
  const none = prototypeWindow.ripAgg('보험 · 세금 정리')

  expect(none.up.merged).toBe(false)
  expect(none.up.pct).toBe(0)
  expect(none.up.parts).toEqual([])
})
