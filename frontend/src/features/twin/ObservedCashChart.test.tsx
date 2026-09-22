import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, it } from 'vitest'
import { ObservedCashChart } from './ObservedCashChart'
afterEach(cleanup)
it('keeps the observed monthly flow distinct from account balances and allows day inspection', () => {
  const { rerender } = render(
    <ObservedCashChart
      month="2026-08"
      rows={[
        { date: '2026-08-01', cashIn: 1000, cashOut: 0, cumulative: 1000 },
        { date: '2026-08-02', cashIn: 0, cashOut: 400, cumulative: 600 },
      ]}
    />,
  )
  const oldPoints = screen.getByRole('img').querySelector('polyline')?.getAttribute('points')
  fireEvent.click(screen.getByRole('button', { name: '1' }))
  expect(screen.getByText('8월 1일')).toBeVisible()
  expect(screen.getByText(/통장 잔액과는 달라요/)).toBeVisible()
  rerender(
    <ObservedCashChart
      month="2026-09"
      rows={[
        { date: '2026-09-01', cashIn: 0, cashOut: 100, cumulative: -100 },
        { date: '2026-09-02', cashIn: 2000, cashOut: 0, cumulative: 1900 },
      ]}
    />,
  )
  expect(
    screen
      .getByRole('img', { name: '2026-09 일별 누적 현금흐름' })
      .querySelector('polyline')
      ?.getAttribute('points'),
  ).not.toBe(oldPoints)
  expect(screen.getByText('9월 2일')).toBeVisible()
})
