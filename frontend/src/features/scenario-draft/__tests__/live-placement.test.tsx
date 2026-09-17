import { cleanup, screen } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { renderPrototype } from '@/app/prototype/renderPrototype'
import { prototypeWindow } from '@/shared/lib/prototype-runtime'
const monthly = Array.from({ length: 12 }, (_, i) => ({
  month: `${2026 + Math.floor((8 + i) / 12)}-${String(((8 + i) % 12) + 1).padStart(2, '0')}`,
  endingBalance: 1234500 + i * 10000,
  netCashFlow: 10000,
}))
afterEach(cleanup)
it('retains original placement controls with actual money/months and disables unavailable edits', () => {
  renderPrototype(
    <prototypeWindow.SimPlace
      picked={['card_live']}
      spans={{ card_live: [1, 2] }}
      plans={{ card_live: { starts: [1], len: 2 } }}
      live={{
        monthly,
        goals: monthly.map((m) => ({ month: m.month, targetBalance: 1100000 })),
        labels: { card_live: '저장된 직원 채용' },
        locks: { card_live: true },
      }}
      onNext={vi.fn()}
    />,
  )
  expect(screen.getByText('AI 추천 배치')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: '지금 배치 저장' })).toBeDisabled()
  expect(screen.getByRole('button', { name: /저장된 직원 채용 배치/ })).toBeDisabled()
  expect(screen.getByRole('button', { name: /저장된 직원 채용 배치/ })).toHaveAttribute(
    'draggable',
    'false',
  )
  expect(screen.getAllByText('2026-09').length).toBeGreaterThan(0)
  expect(screen.getAllByText('123.45').length).toBeGreaterThan(0)
  expect(screen.queryByText(/화면 확인용 예시예요/)).not.toBeInTheDocument()
  expect(screen.getByText(/일정 변경은 이전 단계/)).toBeInTheDocument()
})
