import { cleanup, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, it, vi } from 'vitest'
import { renderPrototype } from './renderPrototype'

afterEach(() => {
  cleanup()
  window.location.hash = ''
})

it('미연동 배치 확정은 실제 결과로 이동하지 않고 명시적인 예시 이동을 제공한다', async () => {
  window.scrollTo = vi.fn()
  window.location.hash = 'sim-place'
  const user = userEvent.setup()
  renderPrototype()
  await user.click(screen.getByRole('button', { name: /결과 보기/ }))
  await user.click(screen.getByRole('button', { name: '이 배치로 확정' }))
  expect(window.location.hash).toBe('#sim-place')
  expect(screen.getByText(/아직 실제 계산에 연결되지 않았어요/)).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: '결과 예시 보기' }))
  expect(window.location.hash).toBe('#sim-result')
})

/** 나비효과 모달을 열고 매출 효과 비율 칸을 돌려준다. */
async function openRipple(user: ReturnType<typeof userEvent.setup>) {
  await user.click(screen.getAllByTitle('눌러서 나비효과 고치기')[0]!)
  return screen.getByLabelText('매출 효과 비율 (%)')
}

it('켠 카드의 비율이 비어 있으면 실행을 막고 이유를 말한다 (FR-SCN-014)', async () => {
  window.scrollTo = vi.fn()
  window.location.hash = 'sim-place'
  const user = userEvent.setup()
  renderPrototype()

  await user.clear(await openRipple(user))
  await user.click(screen.getByRole('button', { name: /시뮬레이션에 적용하기/ }))

  expect(screen.getByRole('button', { name: /결과 보기/ })).toBeDisabled()
  expect(screen.getByText(/값을 입력해 주세요/)).toBeInTheDocument()
})

it('비운 비율을 다시 채우면 실행이 풀린다', async () => {
  window.scrollTo = vi.fn()
  window.location.hash = 'sim-place'
  const user = userEvent.setup()
  renderPrototype()

  await user.clear(await openRipple(user))
  await user.click(screen.getByRole('button', { name: /시뮬레이션에 적용하기/ }))
  expect(screen.getByRole('button', { name: /결과 보기/ })).toBeDisabled()

  await user.type(await openRipple(user), '12')
  await user.click(screen.getByRole('button', { name: /시뮬레이션에 적용하기/ }))
  expect(screen.getByRole('button', { name: /결과 보기/ })).toBeEnabled()
})

it('0 으로 확정한 비율은 미입력과 달리 막지 않는다', async () => {
  window.scrollTo = vi.fn()
  window.location.hash = 'sim-place'
  const user = userEvent.setup()
  renderPrototype()

  const pct = await openRipple(user)
  await user.clear(pct)
  await user.type(pct, '0')
  await user.click(screen.getByRole('button', { name: /시뮬레이션에 적용하기/ }))

  expect(screen.getByRole('button', { name: /결과 보기/ })).toBeEnabled()
})

it('적용하지 않은 카드는 비율이 비어 있어도 막지 않는다 (FR-SCN-020)', async () => {
  window.scrollTo = vi.fn()
  window.location.hash = 'sim-place'
  const user = userEvent.setup()
  renderPrototype()

  await user.clear(await openRipple(user))
  await user.click(screen.getByRole('button', { name: '적용 안 하기' }))

  expect(screen.getByRole('button', { name: /결과 보기/ })).toBeEnabled()
})

it('효과를 껐다 켜면 비율이 복원된다 (FR-SCN-020)', async () => {
  window.scrollTo = vi.fn()
  window.location.hash = 'sim-place'
  const user = userEvent.setup()
  renderPrototype()

  const pct = await openRipple(user)
  await user.clear(pct)
  await user.type(pct, '23')
  await user.click(screen.getByRole('button', { name: '적용 안 하기' }))

  // 껐다고 입력을 버리지 않는다 — 다시 켜면 그대로여야 한다.
  expect(await openRipple(user)).toHaveDisplayValue('23')
  await user.click(screen.getByRole('button', { name: /시뮬레이션에 적용하기/ }))
  expect(screen.getByRole('button', { name: /결과 보기/ })).toBeEnabled()
})
