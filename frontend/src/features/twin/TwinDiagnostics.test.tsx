import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { useTwin } from './useTwin'
import { TwinDiagnosticFlow, TwinDiagnosticSummary } from './TwinDiagnostics'
import { TwinReport } from './TwinReport'
import { DiagnosticCostChart } from './DiagnosticCostChart'
vi.mock('./useTwin', () => ({ useTwin: vi.fn() }))
vi.mock('@/features/diagnostic-summary/TwinAiSummary', () => ({
  TwinAiSummary: ({ period, month }: { period: string; month?: string }) => (
    <div>AI 요약 자리 {period} {month}</div>
  ),
}))
afterEach(cleanup)
it('does not claim completed months are absent when only legacy category evidence is missing', () => {
  render(<DiagnosticCostChart diagnostic={{ monthlyAverageCashOut: 500, monthlyAverageCashOutByCategory: null }} />)
  expect(screen.getByText('저장된 분석에서 비용 분류의 집계 근거를 확인할 수 없어요.')).toBeVisible()
  expect(screen.queryByText('비용 구성을 계산할 완료 월이 없어요.')).not.toBeInTheDocument()
})
it('removes the assumptions toolbar from the store analysis result too', () => {
  state()
  render(<TwinReport onReview={vi.fn()} />)
  expect(screen.getByRole('heading', { name: '가게 분석 결과' })).toBeVisible()
  expect(screen.queryByText(/가정 확인·수정|계산 상태·자료 범위|확인된 자료 출처/)).not.toBeInTheDocument()
  expect(screen.getByRole('button', { name: '거래 확인하러 가기' })).toBeEnabled()
})
function state(twin: object = {}) {
  vi.mocked(useTwin).mockReturnValue({
    data: {
      twin: {
        ...twin,
        baseDate: '2026-09-22',
        diagnostic: {
          analysisStart: '2025-10-01',
          analysisEnd: '2026-09-22',
          actualCashIn: 900,
          analyzedMonths: [
            { month: '2026-08', cashIn: 1000, cashOut: 400, netCashFlow: 600 },
            { month: '2026-09', cashIn: 900, cashOut: 200, netCashFlow: 700 },
          ],
        },
      },
      baseline: {},
    },
  } as unknown as ReturnType<typeof useTwin>)
}
it('uses the observed period total instead of the current month in the annual report', () => {
  state()
  render(<TwinDiagnosticSummary onFlow={vi.fn()} />)
  expect(screen.getByText('최근 1년 현금흐름 요약')).toBeVisible()
  expect(screen.getByText('1,900원')).toBeVisible()
  expect(screen.getByText('600원')).toBeVisible()
  expect(screen.getByText('1,300원')).toBeVisible()
  expect(screen.queryByText(/가정 확인·수정|계산 상태·자료 범위/)).not.toBeInTheDocument()
  // 요약 리포트에는 최근 1년 AI 요약을 붙인다 (OQ-065).
  expect(screen.getByText('AI 요약 자리 YEAR')).toBeInTheDocument()
})
it('titles the selected month detail without an AI or static summary heading and removes the forecast toolbar', () => {
  state()
  render(<QueryClientProvider client={new QueryClient()}><TwinDiagnosticFlow /></QueryClientProvider>)
  // 돈 흐름 탭은 정적 "N월 현금흐름 요약" 제목을 두지 않고, 선택한 달의 AI 요약만 붙인다 (S15P21A308-493).
  // 이번 달(9월)은 프로토타입처럼 관측 그래프·고정비 카드 없이 "앞으로 30일" 만 둔다.
  expect(screen.getByText('앞으로 30일, 통장에 남는 돈')).toBeVisible()
  expect(screen.queryByText(/상세 거래 내역|현금흐름 요약|분석 요약/)).not.toBeInTheDocument()
  expect(screen.getByText('AI 요약 자리 MONTH 2026-09')).toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: '2026-08 선택' }))
  expect(screen.getByText('AI 요약 자리 MONTH 2026-08')).toBeInTheDocument()
  expect(screen.getByText('8월 상세 거래 내역')).toBeVisible()
  expect(screen.queryByText('앞으로 30일, 통장에 남는 돈')).not.toBeInTheDocument()
  expect(screen.queryByText(/현금흐름 요약|분석 요약/)).not.toBeInTheDocument()
  expect(
    screen.queryByText(/12개월 예상 매출과 자료 범위|가정 확인·수정|계산 상태·자료 범위/),
  ).not.toBeInTheDocument()
})
it('passes the engine-known upcoming items of the frozen twin into the 30-day cards', () => {
  state({
    upcomingEstimatedCashflows: [
      { date: '2026-10-20', direction: 'OUT', amount: 1125000, kind: 'LOAN_REPAYMENT', label: '대출 상환' },
    ],
  })
  render(<QueryClientProvider client={new QueryClient()}><TwinDiagnosticFlow /></QueryClientProvider>)
  const out = screen.getByRole('region', { name: '앞으로 30일 나갈 돈' })
  expect(out).toHaveTextContent('대출 상환예상')
  expect(out).toHaveTextContent('-1,125,000원')
  expect(out).not.toHaveTextContent('현재 등록된 지급 예정이 없어요.')
  expect(screen.getByRole('region', { name: '앞으로 30일 들어올 돈' })).toHaveTextContent(
    '현재 등록된 입금 예정이 없어요.',
  )
})
it('offers a retry without the removed error paragraph or fabricated totals', () => {
  const refresh = vi.fn()
  vi.mocked(useTwin).mockReturnValue({ error: new Error(), refresh } as unknown as ReturnType<
    typeof useTwin
  >)
  render(<TwinDiagnosticSummary onFlow={vi.fn()} />)
  fireEvent.click(screen.getByRole('button', { name: '분석 다시 확인' }))
  expect(refresh).toHaveBeenCalledOnce()
  expect(screen.queryByText(/분석 자료를 불러오지 못했어요|자료 부족/)).not.toBeInTheDocument()
})
