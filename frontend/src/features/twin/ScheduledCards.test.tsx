import { cleanup, render, screen, within } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { ScheduledCards } from './ScheduledCards'
import { DiagnosticCostChart } from './DiagnosticCostChart'
import { daysBetween, daysLeftLabel, scheduledName, scheduledSubtitle, shortDate } from './scheduledView'

afterEach(cleanup)

it('computes calendar-day differences and labels without time-of-day drift', () => {
  expect(daysBetween('2026-09-16', '2026-09-29')).toBe(13)
  expect(daysBetween('2026-09-16', '2026-10-01')).toBe(15)
  expect(daysBetween('2026-09-16', '2026-09-14')).toBe(-2)
  expect(shortDate('2026-08-05')).toBe('8.5')
  expect(daysLeftLabel(0)).toBe('오늘')
  expect(daysLeftLabel(23)).toBe('23일 뒤')
})

it('names POS settlement expectations instead of showing them as unclassified', () => {
  expect(scheduledName({ source: 'POS', direction: 'IN', category: 'UNKNOWN' })).toBe('카드 매출 정산')
  expect(scheduledName({ source: 'USER', direction: 'IN', category: 'UNKNOWN' })).toBe('미분류')
  expect(scheduledName({ source: 'POS', direction: 'OUT', category: 'FIXED_OPEX' })).toBe('고정비')
  expect(scheduledName({ source: 'USER', direction: 'OUT' })).toBe('기타')
})

it('shows a subtitle only when reconciliation still needs attention', () => {
  expect(scheduledSubtitle('UNMATCHED')).toBeUndefined()
  expect(scheduledSubtitle('PENDING')).toBe('정산 확인 필요')
  expect(scheduledSubtitle(undefined)).toBe('정산 확인 필요')
})

it('renders two cards with signed sums and the original row wording', () => {
  const onPlanned = vi.fn()
  render(
    <ScheduledCards
      baseDate="2026-08-02"
      onPlanned={onPlanned}
      rows={[
        {
          scheduledCashflowId: 'out-1',
          direction: 'OUT',
          category: 'FIXED_OPEX',
          amount: 380000,
          expectedAt: '2026-08-14T15:00:00Z',
          source: 'USER_INPUT',
          reconciliationStatus: 'UNMATCHED',
        },
        {
          scheduledCashflowId: 'out-2',
          direction: 'OUT',
          category: 'PAYROLL',
          amount: 2500000,
          expectedAt: '2026-08-24T15:00:00Z',
          source: 'FINANCIAL_DATA',
          reconciliationStatus: 'UNMATCHED',
        },
        {
          scheduledCashflowId: 'in-1',
          direction: 'IN',
          category: 'UNKNOWN',
          amount: 1680000,
          expectedAt: '2026-08-26T15:00:00Z',
          source: 'POS',
          reconciliationStatus: 'PENDING',
        },
        {
          scheduledCashflowId: 'in-2',
          direction: 'IN',
          category: 'SALES',
          amount: 400000,
          expectedAt: '2026-08-27T15:00:00Z',
          source: 'FINANCIAL_DATA',
          reconciliationStatus: 'DELAYED',
        },
      ]}
    />,
  )
  const out = screen.getByRole('region', { name: '앞으로 나갈 돈' })
  expect(within(out).getByText('-2,880,000원')).toBeInTheDocument()
  expect(within(out).queryByText(/건$/)).not.toBeInTheDocument()
  expect(within(out).getByText('8.15')).toBeInTheDocument()
  expect(within(out).getByText('13일 뒤')).toBeInTheDocument()
  expect(within(out).getByText('고정비')).toBeInTheDocument()
  expect(within(out).queryByText(/예정 금액|정산 확인/)).not.toBeInTheDocument()
  expect(within(out).getByText('-380,000원')).toBeInTheDocument()
  expect(within(out).getByText('-2,500,000원')).toBeInTheDocument()
  expect(within(out).getByRole('button', { name: /예정 추가/ })).toBeEnabled()

  const incoming = screen.getByRole('region', { name: '앞으로 들어올 돈' })
  expect(within(incoming).getByText('+2,080,000원')).toBeInTheDocument()
  expect(within(incoming).getByText('+1,680,000원')).toBeInTheDocument()
  expect(within(incoming).getAllByText('정산 확인 필요')).toHaveLength(2)
  expect(within(incoming).queryByText(/등록된 예정 금액/)).not.toBeInTheDocument()
  expect(within(incoming).getByText('+400,000원')).toBeInTheDocument()
  expect(within(incoming).getByText('카드 매출 정산')).toBeInTheDocument()
  expect(within(incoming).queryByText('미분류')).not.toBeInTheDocument()
  expect(within(incoming).getByText('8.28')).toBeInTheDocument()
  expect(within(incoming).getByText('26일 뒤')).toBeInTheDocument()
  expect(within(incoming).queryByText(/늦어요|미정/)).not.toBeInTheDocument()
})

it('keeps the empty notes per direction and hides the sum', () => {
  render(<ScheduledCards baseDate="2026-09-16" rows={[]} />)
  expect(screen.getByText('현재 등록된 지급 예정이 없어요.')).toBeInTheDocument()
  expect(screen.getByText('현재 등록된 입금 예정이 없어요.')).toBeInTheDocument()
  expect(screen.queryByText(/원$/)).not.toBeInTheDocument()
  expect(screen.getByRole('button', { name: /예정 추가/ })).toBeDisabled()
})

it('lists categories as horizontal bars with share, amount and count', () => {
  render(
    <DiagnosticCostChart
      label="2026-09 관측 지출 구성"
      diagnostic={{
        monthlyAverageCashOut: 8330000,
        monthlyAverageCashOutByCategory: [
          { category: 'MATERIAL_COST', monthlyAverage: 3200000, transactionCount: 41 },
          { category: 'PAYROLL', monthlyAverage: 2500000, transactionCount: 2 },
        ],
      }}
    />,
  )
  const list = screen.getByRole('list', { name: '2026-09 관측 지출 구성' })
  const items = within(list).getAllByRole('listitem')
  expect(items).toHaveLength(2)
  expect(items[0]).toHaveTextContent('식자재비')
  expect(items[0]).toHaveTextContent('38%')
  expect(items[0]).toHaveTextContent('3,200,000원')
  expect(items[0]).toHaveTextContent('41건')
  expect(items[1]).toHaveTextContent('30%')
  expect(items[1]).toHaveTextContent('2건')
  const fills = list.querySelectorAll<HTMLElement>('[class*="costFill"]')
  expect(parseFloat(fills[0]!.style.width)).toBeCloseTo(38.415, 2)
  expect(parseFloat(fills[1]!.style.width)).toBeCloseTo(30.012, 2)
  expect(fills[0]!.style.background).toBe('var(--ink-900)')
  expect(fills[1]!.style.background).toBe('var(--ink-300)')
})

it('falls back to the largest item as full width when the total is unknown', () => {
  render(
    <DiagnosticCostChart
      diagnostic={{
        monthlyAverageCashOut: null,
        monthlyAverageCashOutByCategory: [
          { category: 'PAYROLL', monthlyAverage: 200, transactionCount: 1 },
          { category: 'UNKNOWN', monthlyAverage: 100, transactionCount: 3 },
        ],
      }}
    />,
  )
  const fills = document.querySelectorAll<HTMLElement>('[class*="costFill"]')
  expect(fills[0]!.style.width).toBe('100%')
  expect(fills[1]!.style.width).toBe('50%')
  expect(screen.getAllByText('비중 확인 전')).toHaveLength(2)
})
