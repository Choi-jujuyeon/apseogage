import { act, cleanup, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { AppProviders } from '@/app/providers'
import { queryClient } from '@/app/providers/query-client'
import { useSession } from '@/features/auth'
import { useSelectedBusiness } from '@/features/business'
import { PublicResultReport } from '../PublicResultReport'

const id = 'res_01JAV8Q3M7XKPZ9WY2RTBCDEFG'
const basis = {
  baseDate: '2026-09-01',
  baseMonth: '2026-09',
  twinVersion: 3,
  scenarioVersion: 2,
  engineVersion: '1',
}
const monthly = Array.from({ length: 12 }, (_, i) => ({
  month: `${i < 4 ? 2026 : 2027}-${String(((i + 8) % 12) + 1).padStart(2, '0')}`,
  cashIn: 500000,
  cashOut: 376544,
  netCashFlow: 123456,
  endingBalance: 456789,
}))
const report = {
  resultId: id,
  resultKind: 'FINAL',
  basis,
  verdict: { level: 'WARNING', reason: '서버가 계산한 최소 유지 잔액 미달' },
  summary: {
    annualNetCashFlow: 1481472,
    averageMonthlyNetCashFlow: 123456,
    negativeNetCashFlowMonthCount: 0,
    endingBalance: 456789,
  },
  dailyRisk: {
    riskBasis: { from: '2026-09-01', to: '2026-09-30', resolution: 'DAILY', limitations: [] },
    minimumBalance: 345678,
    minimumBalanceAt: '2026-09-10',
    minimumReserveAmount: 400000,
    maximumShortfall: 0,
    minimumReserveMargin: -54322,
  },
  monthlyRisk: {
    riskBasis: { from: '2026-09', to: '2027-08', resolution: 'MONTHLY', limitations: [] },
    minimumMonthEndBalance: 456789,
    minimumMonthEndBalanceMonth: '2026-09',
    reserveBreachMonthCount: 0,
    maximumMonthEndShortfall: 0,
  },
  currentMonthBasis: {},
  historicalActualMonthly: [],
  scenarioMonthly: monthly,
  baselineMonthly: monthly.map((m) => ({ ...m, netCashFlow: 223456 })),
  causeContributions: [
    { cardId: 'card_real', label: '계산된 카드 영향', impactAmount: -654321, share: 1 },
  ],
  improvementSuggestions: [
    {
      suggestionId: 'opt_real',
      candidateResultId: id,
      change: '저장된 개선안',
      minimumBalance: 555555,
      minimumBalanceDelta: 209877,
      evidence: ['저장된 탐색 근거'],
      limitations: [],
      rank: 1,
    },
  ],
  dataBasis: { limitations: ['과거 실적은 미제공'] },
}
function stub(read: () => Promise<Response> = async () => Response.json(report)) {
  const fetcher = vi.fn((input: RequestInfo | URL, _init?: RequestInit) => {
    const url = String(input)
    if (url.endsWith('/businesses'))
      return Promise.resolve(
        Response.json({
          content: [
            {
              businessId: 'biz_real',
              primaryStoreId: 'str_real',
              name: '실제 가게',
              role: 'OWNER',
            },
          ],
        }),
      )
    if (url.endsWith('/explanation'))
      return Promise.resolve(Response.json({ code: 'AI_UNAVAILABLE' }, { status: 503 }))
    if (url.endsWith('/daily'))
      return Promise.resolve(
        Response.json({
          resultId: id,
          basis,
          granularity: 'DAILY',
          dailyRisk: report.dailyRisk,
          days: [
            {
              date: '2026-09-10',
              startingBalance: 345700,
              cashIn: 0,
              cashOut: 22,
              endingBalance: 345678,
              confidence: 'LOW',
              events: [
                {
                  eventId: 'cfe_real',
                  label: null,
                  direction: 'OUT',
                  amount: 22,
                  status: 'SCENARIO',
                  sourceType: 'USER_INPUT',
                },
              ],
            },
          ],
        }),
      )
    return read()
  })
  vi.stubGlobal('fetch', fetcher)
  return fetcher
}
beforeEach(() => {
  useSession.getState().signIn(
    {
      accessToken: 'result-token',
      refreshToken: 'refresh',
      user: { userId: 'usr_result', email: null, nickname: '사장님' },
    },
    false,
  )
  useSelectedBusiness.getState().select('biz_real')
})
afterEach(() => {
  cleanup()
  queryClient.clear()
  useSession.getState().clear()
  vi.unstubAllGlobals()
  localStorage.clear()
  sessionStorage.clear()
})
const show = () =>
  render(
    <AppProviders>
      <PublicResultReport resultId={id} />
    </AppProviders>,
  )
it('opens the lowest month and restores the selectable monthly table without substituting missing actuals', async () => {
  stub(async () =>
    Response.json({
      ...report,
      monthlyRisk: { ...report.monthlyRisk, minimumMonthEndBalanceMonth: '2026-11' },
    }),
  )
  show()
  await screen.findByText('서버가 계산한 최소 유지 잔액 미달')
  expect(screen.getByRole('button', { name: '2026년 11월 상세 보기' })).toHaveAttribute(
    'aria-pressed',
    'true',
  )
  expect(screen.queryByRole('table', { name: '월별 비교 수치' })).not.toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: '달마다 숫자로 보기' }))
  const table = screen.getByRole('table', { name: '월별 비교 수치' })
  expect(within(table).getAllByText('자료 없음')).toHaveLength(12)
  await userEvent.click(within(table).getByRole('button', { name: '2027년 1월 선택' }))
  expect(screen.getByRole('button', { name: '2027년 1월 상세 보기' })).toHaveAttribute(
    'aria-pressed',
    'true',
  )
  await userEvent.click(screen.getByRole('button', { name: '표 접기' }))
  expect(screen.queryByRole('table', { name: '월별 비교 수치' })).not.toBeInTheDocument()
})
it('reads SIM-02 independently of AI failures and renders stored cash metrics without invented observed cash or P&L', async () => {
  const fetcher = stub()
  show()
  expect(await screen.findByText('서버가 계산한 최소 유지 잔액 미달')).toBeVisible()
  expect(screen.getByTitle('345,678원')).toHaveTextContent('34.5678만원')
  expect(screen.getByTitle('456,789원')).toHaveTextContent('45.6789만원')
  expect(screen.getByText('계산된 카드 영향')).toBeVisible()
  expect(screen.getByText('-654,321원')).toBeVisible()
  expect(screen.getByText('저장된 개선안')).toBeVisible()
  expect(screen.getByText('마지막 확인 잔액은 제공되지 않았어요.')).toBeVisible()
  expect(screen.getByRole('img', { name: /월별 순현금흐름/ })).toBeVisible()
  expect(screen.getByRole('checkbox', { name: '기본 예상도 보기' })).not.toBeChecked()
  expect(screen.getByRole('button', { name: '이 계획을 목표로 저장' })).toBeDisabled()
  const call = fetcher.mock.calls.find(([url]) => String(url).endsWith(id))!
  expect(call[0]).toBe(`/api/v1/businesses/biz_real/stores/str_real/simulation-results/${id}`)
  expect(new Headers(call[1]?.headers).get('Authorization')).toBe('Bearer result-token')
})
it('loads stored SIM-03 daily details only when opened', async () => {
  const fetcher = stub()
  show()
  await screen.findByText('서버가 계산한 최소 유지 잔액 미달')
  expect(fetcher.mock.calls.some(([u]) => String(u).endsWith('/daily'))).toBe(false)
  await userEvent.click(screen.getByRole('button', { name: '30일 일별 흐름 확인' }))
  expect(await screen.findByRole('table', { name: '30일 일별 현금흐름' })).toBeVisible()
  expect(screen.getByText('22원')).toBeVisible()
})
it('failed revalidation hides prior financial facts and permits an explicit retry', async () => {
  let missing = false
  stub(async () =>
    missing ? Response.json({ code: 'RESULT_NOT_FOUND' }, { status: 404 }) : Response.json(report),
  )
  show()
  await screen.findByText('계산된 카드 영향')
  missing = true
  await act(async () => {
    await queryClient.invalidateQueries({ queryKey: ['simulation-result'] })
  })
  const retry = await screen.findByRole('button', { name: '계산 결과 다시 불러오기' })
  expect(screen.queryByText('계산된 카드 영향')).not.toBeInTheDocument()
  expect(screen.queryByTitle('345,678원')).not.toBeInTheDocument()
  missing = false
  await userEvent.click(retry)
  expect(await screen.findByText('계산된 카드 영향')).toBeVisible()
})
it.each([
  { resultId: 'res_other' },
  { summary: { ...report.summary, endingBalance: Number.MAX_SAFE_INTEGER + 1 } },
  { scenarioMonthly: [...monthly].reverse() },
])(
  'rejects invalid result identity, unsafe money or a mismatched month axis: %j',
  async (invalid) => {
    stub(async () =>
      Response.json({
        ...report,
        ...invalid,
      }),
    )
    show()
    await screen.findByRole('button', { name: '계산 결과 다시 불러오기' })
    expect(screen.queryByText('계산된 카드 영향')).not.toBeInTheDocument()
  },
)
it('does not label an unevaluable goal as zero shortfall months', async () => {
  stub(async () =>
    Response.json({
      ...report,
      goalEvaluation: {
        status: 'NOT_EVALUABLE',
        riskResolution: 'MONTHLY',
        shortfallMonthCount: 0,
        limitations: ['매출 없음'],
      },
    }),
  )
  show()
  expect(await screen.findByText('평가에 필요한 자료가 부족해요.')).toBeVisible()
  expect(screen.queryByText('목표 미달 0개월')).not.toBeInTheDocument()
})
it('logout suppresses a late financial response', async () => {
  let resolve!: (r: Response) => void
  const fetcher = stub(
    () =>
      new Promise((r) => {
        resolve = r
      }),
  )
  show()
  await waitFor(() => expect(fetcher.mock.calls.some(([u]) => String(u).endsWith(id))).toBe(true))
  act(() => useSession.getState().clear())
  await act(async () => resolve(Response.json(report)))
  expect(screen.queryByText('계산된 카드 영향')).not.toBeInTheDocument()
})
