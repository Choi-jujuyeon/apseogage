import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, it, vi } from 'vitest'
import { PrototypeV7App } from './PrototypeV7App'

afterEach(() => {
  cleanup()
  window.location.hash = ''
})

it('미연동 배치 확정은 실제 결과로 이동하지 않고 명시적인 예시 이동을 제공한다', async () => {
  window.scrollTo = vi.fn()
  window.location.hash = 'sim-place'
  const user = userEvent.setup()
  render(<PrototypeV7App />)
  await user.click(screen.getByRole('button', { name: /결과 보기/ }))
  await user.click(screen.getByRole('button', { name: '이 배치로 확정' }))
  expect(window.location.hash).toBe('#sim-place')
  expect(screen.getByText(/아직 실제 계산에 연결되지 않았어요/)).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: '결과 예시 보기' }))
  expect(window.location.hash).toBe('#sim-result')
})
