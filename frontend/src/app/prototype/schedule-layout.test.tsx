import { cleanup, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, it, vi } from 'vitest'
import { renderPrototype } from './renderPrototype'
import { prototypeWindow } from '@/shared/lib/prototype-runtime'

afterEach(cleanup)
const months = Array.from({ length: 12 }, (_, i) =>
  `${2026 + Math.floor((8 + i) / 12)}-${String((8 + i) % 12 + 1).padStart(2, '0')}`)

it('shows compact month labels while preserving the full year in accessible names', () => {
  renderPrototype(<prototypeWindow.SimWhen picked={['hire']} liveMonths={months}
    plans={{ hire: { starts: [0], len: 5 } }} cardLabels={{ hire: '직원 채용' }} />)
  expect(screen.getByRole('button', { name: '2026-09 시작' })).toHaveTextContent(/^9$/)
  expect(screen.getByRole('button', { name: '2027-01 시작' })).toBeDisabled()
  expect(screen.getByRole('button', { name: '2027-02 시작' })).toBeEnabled()
})

it('lets the user repair legacy overlapping starts without losing the duration', async () => {
  const next = vi.fn()
  renderPrototype(<prototypeWindow.SimWhen picked={['hire']} liveMonths={months}
    plans={{ hire: { starts: [0, 1, 2], len: 5 } }} cardLabels={{ hire: '직원 채용' }} onNext={next} />)
  expect(screen.getByRole('button', { name: /카드 배치하러 가기/ })).toBeDisabled()
  await userEvent.click(screen.getByRole('button', { name: '직원 채용 첫 시작 달만 유지' }))
  await userEvent.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
  expect(next.mock.calls[0]?.[2]).toEqual({ hire: { starts: [0], len: 5 } })
})
