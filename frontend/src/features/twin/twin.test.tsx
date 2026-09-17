import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useSession } from '@/features/auth/session'
import { useSelectedBusiness } from '@/features/business'
import { setUnauthorizedRetry } from '@/shared/api/client'
import { twinApi } from './api'
import { TwinReport } from './TwinReport'
import { TwinAnalysis } from './TwinAnalysis'
import { PrototypeV7App } from '@/app/prototype/PrototypeV7App'

const scope = { userId: 'usr_1', businessId: 'biz_1', storeId: 'str_1' }
const months = [
  '2026-09',
  '2026-10',
  '2026-11',
  '2026-12',
  '2027-01',
  '2027-02',
  '2027-03',
  '2027-04',
  '2027-05',
  '2027-06',
  '2027-07',
  '2027-08',
]
export const twinFixture = {
  ...scope,
  twinVersion: 18,
  asOf: '2026-09-16T03:00:00Z',
  baseDate: '2026-09-16',
  availability: 'INCOMPLETE',
  simulationReady: false,
  currentCash: null,
  limitations: ['CASH_INPUT_INCOMPLETE'],
  dataRange: { from: '2025-09-01', to: '2026-09-16', months: 12 },
  diagnostic: {
    analysisStart: '2025-09-01T00:00:00Z',
    analysisEnd: '2026-09-16T03:00:00Z',
    transactionCount: 125,
    recurringPatternCount: 2,
    unclassifiedCount: 3,
    actualCashIn: 100000,
    actualCashOut: null,
    actualNetCashFlow: null,
    monthlyAverageCashIn: 150000,
    monthlyAverageCashOut: null,
    eligibleMonthCount: 2,
    currentCashBalance: null,
    cashBalanceCoverage: 'INCOMPLETE',
    remainingFixedCost: null,
    taxReserve: null,
    availableCash: null,
    analyzedMonths: [
      {
        month: '2026-09',
        cashIn: 100000,
        cashOut: null,
        netCashFlow: null,
        dataStatus: 'INCOMPLETE',
      },
    ],
    completedComparisonMonths: [],
    availability: {
      actualCashFlow: 'INCOMPLETE',
      currentCashBalance: 'INCOMPLETE',
      remainingFixedCost: 'INCOMPLETE',
      taxReserve: 'INCOMPLETE',
      availableCash: 'INCOMPLETE',
    },
  },
  recurringOutflows: [],
  recurringInflows: [],
  scheduledCashflows: [],
  settlementPattern: null,
  assumptions: null,
  sourceWatermark: null,
}
export const baselineFixture = {
  ...scope,
  twinVersion: 18,
  asOf: twinFixture.asOf,
  baseDate: '2026-09-16',
  baseMonth: '2026-09',
  baselineId: 'bsl_public',
  availability: 'INCOMPLETE',
  simulationReady: false,
  summary: { endingBalance: null },
  dailyRisk: null,
  monthlyRisk: null,
  minimumReserveAmount: null,
  engineVersion: null,
  costComponents: [],
  baselineOperatingExpenseMonthly: [],
  currentMonthBasis: {
    month: '2026-09',
    monthStartBalance: null,
    actualCashIn: 100000,
    actualCashOut: null,
    expectedCashIn: null,
    expectedCashOut: null,
  },
  forecastBasis: { model: 'WEEKDAY_AVERAGE', sourceScope: 'OBSERVED', limitations: [] },
  limitations: ['CASH_INPUT_INCOMPLETE'],
  notice: '가정 기반 예상',
  monthly: months.map((month) => ({
    month,
    revenue: 1234567,
    cost: null,
    cashIn: null,
    cashOut: null,
    netCashFlow: null,
    endingBalance: null,
    dataStatus: { revenue: 'AVAILABLE', cost: 'INCOMPLETE', cash: 'INCOMPLETE' },
    confidence: 'LOW',
    assumptions: [],
  })),
}
const queued = {
  jobId: 'job_1',
  type: 'TWIN_BUILD',
  status: 'QUEUED',
  progress: null,
  phase: 'QUEUED',
  retryable: false,
  resultRef: null,
  staleTwin: false,
}
const done = { ...queued, status: 'SUCCEEDED', resultRef: { type: 'TWIN', twinVersion: 18 } }
const json = (data: unknown, status = 200) =>
  new Response(JSON.stringify(data), { status, headers: { 'Content-Type': 'application/json' } })
let requests: { url: string; init?: RequestInit }[]
let route: (url: string, init?: RequestInit) => Promise<Response> | Response
function mount(ui: React.ReactNode) {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })
  return render(<QueryClientProvider client={client}>{ui}</QueryClientProvider>)
}
beforeEach(() => {
  sessionStorage.clear()
  localStorage.clear()
  requests = []
  useSession.setState({
    user: { userId: 'usr_1', nickname: '사장님', email: null },
    accessToken: 'memory-token',
  })
  useSelectedBusiness.setState({ businessId: 'biz_1' })
  setUnauthorizedRetry(null)
  route = (url) => {
    if (url.includes('/alerts'))
      return json({
        content: [],
        unreadCount: 0,
        page: { totalElements: 0, totalPages: 0, number: 0, size: 20 },
      })
    if (url === '/api/v1/businesses')
      return json({
        content: [{ businessId: 'biz_1', primaryStoreId: 'str_1', name: '가게', role: 'OWNER' }],
      })
    if (url.endsWith('/twins/build-job'))
      return json({ code: 'JOB_NOT_FOUND', message: '없음' }, 404)
    if (url.includes('/baseline?')) return json(baselineFixture)
    return json(twinFixture)
  }
  vi.stubGlobal(
    'fetch',
    vi.fn((url, init) => {
      requests.push({ url: String(url), init })
      return route(String(url), init)
    }),
  )
  vi.stubGlobal('scrollTo', vi.fn())
})
afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  useSession.setState({ user: null, accessToken: null })
})

describe('public partial Twin', () => {
  it('loads the selected business from the second page before showing its Twin report', async () => {
    useSelectedBusiness.setState({ businessId: 'biz_21' })
    route = (url) => {
      if (url === '/api/v1/businesses')
        return json({
          content: Array.from({ length: 20 }, (_, index) => ({
            businessId: `biz_${index + 1}`,
            primaryStoreId: `str_${index + 1}`,
            name: `가게 ${index + 1}`,
            role: 'OWNER',
          })),
          page: { number: 0, size: 20, totalElements: 21, totalPages: 2, hasNext: true },
        })
      if (url === '/api/v1/businesses?page=1&size=20')
        return json({
          content: [
            { businessId: 'biz_21', primaryStoreId: 'str_21', name: '선택한 가게', role: 'OWNER' },
          ],
          page: { number: 1, size: 20, totalElements: 21, totalPages: 2, hasNext: false },
        })
      if (url === '/api/v1/businesses/biz_21/stores/str_21/twins/current')
        return json({ ...twinFixture, businessId: 'biz_21', storeId: 'str_21' })
      if (url === '/api/v1/businesses/biz_21/stores/str_21/baseline?twinVersion=18&include=monthly')
        return json({ ...baselineFixture, businessId: 'biz_21', storeId: 'str_21' })
      return json({ code: 'NOT_FOUND', message: '다른 매장' }, 404)
    }
    mount(<TwinReport />)
    expect(await screen.findAllByText('1,234,567원')).toHaveLength(12)
    expect(screen.queryByText('로그인하고 분석할 가게를 선택해 주세요.')).not.toBeInTheDocument()
  })
  it('renders partial revenue separately, unknown cash and a disabled simulation action through shared HTTP', async () => {
    mount(<TwinReport onReview={() => {}} />)
    expect(await screen.findByText('가게 분석 결과')).toBeInTheDocument()
    expect(await screen.findAllByText('1,234,567원')).toHaveLength(12)
    expect(screen.getAllByText('자료 부족').length).toBeGreaterThan(2)
    expect(screen.getByRole('button', { name: '시뮬레이션 돌려보기' })).toBeDisabled()
    expect(screen.queryByText(/^0원$/)).not.toBeInTheDocument()
    const request = requests.find((r) => r.url.endsWith('/twins/current'))!
    expect(new Headers(request.init?.headers).get('Authorization')).toBe('Bearer memory-token')
    expect(request.init?.credentials).toBe('include')
    expect(requests.some((r) => r.init?.method === 'POST')).toBe(false)
  })
  it.each([null, 0])('preserves valid nullable whole-won cash %s', async (value) => {
    route = () => json({ ...twinFixture, currentCash: value })
    expect((await twinApi.current(scope)).currentCash).toBe(value)
  })
  it.each([0.5, Infinity, Number.MAX_SAFE_INTEGER + 1, '1000', undefined])(
    'rejects malformed money %s',
    async (value) => {
      route = () =>
        value === Infinity
          ? new Response(
              JSON.stringify(twinFixture).replace('"currentCash":null', '"currentCash":1e400'),
              { status: 200 },
            )
          : json({ ...twinFixture, currentCash: value })
      await expect(twinApi.current(scope)).rejects.toThrow()
    },
  )
  it.each([401, 404, 503])('never replaces HTTP %i with demo', async (status) => {
    const previous = route
    route = (url, init) =>
      url === '/api/v1/businesses'
        ? previous(url, init)
        : json({ code: 'READ_ERROR', message: '읽기 실패' }, status)
    mount(<TwinReport />)
    expect(await screen.findByRole('alert')).toHaveTextContent('불러오지 못')
    expect(screen.queryByText('1,234,567원')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: '시뮬레이션 돌려보기' })).toBeDisabled()
  })
  it('does not create on mount; repeats uncertain intake with the same UUID after reload', async () => {
    const previous = route
    route = (url, init) =>
      init?.method === 'POST' ? Promise.reject(new TypeError('network')) : previous(url, init)
    const first = mount(<TwinAnalysis />)
    const start = await screen.findByRole('button', { name: '분석 시작' })
    await waitFor(() => expect(start).toBeEnabled())
    expect(requests.some((r) => r.init?.method === 'POST')).toBe(false)
    fireEvent.click(start)
    await screen.findByRole('alert')
    const key = new Headers(requests.find((r) => r.init?.method === 'POST')!.init?.headers).get(
      'Idempotency-Key',
    )
    expect(key).toMatch(/^[0-9a-f-]{36}$/)
    first.unmount()
    mount(<TwinAnalysis />)
    const retry = await screen.findByRole('button', { name: '분석 시작' })
    await waitFor(() => expect(retry).toBeEnabled())
    fireEvent.click(retry)
    await waitFor(() => expect(requests.filter((r) => r.init?.method === 'POST')).toHaveLength(2))
    expect(
      new Headers(requests.filter((r) => r.init?.method === 'POST')[1]!.init?.headers).get(
        'Idempotency-Key',
      ),
    ).toBe(key)
    expect(JSON.stringify(Object.values(sessionStorage))).not.toContain('memory-token')
  })
  it('restores latest server job and resolves the exact completed version', async () => {
    const previous = route
    route = (url, init) => (url.endsWith('/twins/build-job') ? json(done) : previous(url, init))
    const onDone = vi.fn()
    mount(<TwinAnalysis onDone={onDone} />)
    fireEvent.click(await screen.findByRole('button', { name: '분석 결과 보기' }))
    await waitFor(() => expect(onDone).toHaveBeenCalledWith(18))
    cleanup()
    mount(<TwinReport />)
    await screen.findAllByText('1,234,567원')
    expect(requests.some((r) => r.url.endsWith('/twins/18'))).toBe(true)
    expect(requests.some((r) => r.url.includes('baseline?twinVersion=18'))).toBe(true)
    expect(requests.some((r) => r.init?.method === 'POST')).toBe(false)
  })
  it('a timeout is a read error and never job FAILED', async () => {
    const previous = route
    route = (url, init) =>
      url.endsWith('/twins/build-job')
        ? Promise.reject(new DOMException('timeout', 'TimeoutError'))
        : previous(url, init)
    mount(<TwinAnalysis />)
    expect(await screen.findByRole('alert')).toHaveTextContent('분석이 실패한 것은 아니에요')
    expect(screen.queryByRole('button', { name: '분석 다시 시도' })).not.toBeInTheDocument()
  })
  it.each(['sim-intro', 'sim-pick', 'sim-when', 'sim-type', 'sim-place'])(
    'blocks direct new-plan route #%s for partial readiness',
    async (view) => {
      window.history.replaceState(null, '', `/#${view}`)
      mount(<PrototypeV7App />)
      expect(
        await screen.findByRole('heading', { name: '시뮬레이션을 준비하고 있어요' }),
      ).toBeInTheDocument()
      await waitFor(() => expect(requests.some((r) => r.url.includes('/baseline?'))).toBe(true))
      expect(
        within(screen.getByRole('main')).getByRole('button', { name: '시뮬레이션 돌려보기' }),
      ).toBeDisabled()
    },
  )
  it('keeps AI summary and frozen Twin evidence together without sample charts after integration', async () => {
    const previous = route
    route = (url, init) =>
      url.endsWith('/diagnostics/summary')
        ? json({
            month: '2026-08',
            summaryStatus: 'VERIFIED',
            headline: '서버가 확인한 이전 월 진단',
            body: ['8월 확정 자료의 설명이에요.'],
            metrics: [],
            basis: {
              twinVersion: 17,
              asOf: '2026-09-01T00:00:00Z',
              sourceSyncedAt: '2026-09-01T00:00:00Z',
              stale: false,
            },
            coverage: { unclassifiedTransactionCount: 0, unmatchedSettlementCount: 0 },
            limitations: [],
            notice: null,
            verification: { checkedFigures: 0, mismatchCount: 0 },
          })
        : previous(url, init)
    window.history.replaceState(null, '', '/#first')
    mount(<PrototypeV7App />)
    expect(await screen.findByText('서버가 확인한 이전 월 진단')).toBeVisible()
    const summary = screen.getByRole('region', { name: '한 줄 진단' })
    expect(summary).toHaveTextContent('2026년 8월')
    expect(summary).toHaveTextContent('아래 관측 자료의 기간·기준과 구분')
    expect(await screen.findByText('2026-09 1일부터 분석 시점까지 관측된 돈')).toBeInTheDocument()
    expect(screen.getByText(/분석 기간 2025-09-01 ~ 2026-09-16/)).toBeVisible()
    expect(screen.getByText(/관측된 계좌 자료가 전체 가게 거래를 뜻하지는 않아요/)).toBeVisible()
    expect(screen.getAllByText('100,000원').length).toBeGreaterThan(0)
    expect(screen.queryByText('15,300,000원')).not.toBeInTheDocument()
    expect(screen.queryByText(/아래 돈 흐름·매출 차트는 화면 확인용 예시/)).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: '평소와 다른 점' })).toBeEnabled()
  })
  it('keeps the live dashboard from presenting a sample ACTIVE plan', async () => {
    window.history.replaceState(null, '', '/#dash-plan')
    mount(<PrototypeV7App />)
    expect(await screen.findByText('현재 적용 계획의 결과를 확인할 수 없어요.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '다른 계획 만들기' })).toBeDisabled()
    expect(
      screen.queryByText('앞으로 1년, 돈이 모자라는 달 없이 버틸 수 있어요.'),
    ).not.toBeInTheDocument()
  })
  it('does not let a previous store response replace a newly selected scope', async () => {
    let resolveOld!: (r: Response) => void
    const previous = route
    route = (url, init) => {
      if (url === '/api/v1/businesses')
        return json({
          content: [
            { businessId: 'biz_1', primaryStoreId: 'str_1' },
            { businessId: 'biz_2', primaryStoreId: 'str_2' },
          ],
        })
      if (url.includes('biz_1/stores/str_1/twins/current'))
        return new Promise((r) => {
          resolveOld = r
        })
      if (url.includes('biz_2/stores/str_2/twins/current'))
        return json({
          ...twinFixture,
          businessId: 'biz_2',
          storeId: 'str_2',
          diagnostic: { ...twinFixture.diagnostic, monthlyAverageCashIn: 888888 },
        })
      if (url.includes('biz_2/stores/str_2/baseline'))
        return json({ ...baselineFixture, businessId: 'biz_2', storeId: 'str_2' })
      return previous(url, init)
    }
    mount(<TwinReport />)
    await waitFor(() => expect(resolveOld).toBeDefined())
    act(() => useSelectedBusiness.setState({ businessId: 'biz_2' }))
    expect(await screen.findByText('888,888원')).toBeInTheDocument()
    resolveOld(json(twinFixture))
    await waitFor(() => expect(screen.queryByText('150,000원')).not.toBeInTheDocument())
  })
  it('provides real transaction review for unconfirmed candidates without claiming a network failure', async () => {
    const previous = route
    route = (url, init) =>
      init?.method === 'POST'
        ? json({ code: 'UNCONFIRMED_CANDIDATES_EXIST', message: '확인 필요' }, 422)
        : previous(url, init)
    const onReview = vi.fn()
    mount(<TwinAnalysis onReview={onReview} />)
    const start = await screen.findByRole('button', { name: '분석 시작' })
    await waitFor(() => expect(start).toBeEnabled())
    fireEvent.click(start)
    expect(await screen.findByRole('alert')).toHaveTextContent('반복 거래 후보')
    fireEvent.click(screen.getByRole('button', { name: '거래 확인하러 가기' }))
    expect(onReview).toHaveBeenCalledOnce()
  })
  it('restores an already-running job after an intake conflict', async () => {
    const previous = route
    let accepted = false
    route = (url, init) => {
      if (init?.method === 'POST') {
        accepted = true
        return json({ code: 'TWIN_BUILD_ALREADY_RUNNING', message: '진행 중' }, 409)
      }
      if (accepted && url.endsWith('/twins/build-job')) return json(queued)
      return previous(url, init)
    }
    mount(<TwinAnalysis />)
    const start = await screen.findByRole('button', { name: '분석 시작' })
    await waitFor(() => expect(start).toBeEnabled())
    fireEvent.click(start)
    expect(await screen.findByRole('alert')).toHaveTextContent('진행 중인 분석')
    fireEvent.click(screen.getByRole('button', { name: '진행 중인 분석 확인' }))
    expect(
      await screen.findByRole('heading', { name: '분석 순서를 기다리고 있어요' }),
    ).toBeInTheDocument()
  })
  it('server latest restoration supersedes an old local terminal cursor', async () => {
    sessionStorage.setItem(
      'apseogage:job-cursor:v1:["usr_1","biz_1","str_1","INITIAL_SYNC","manual-twin-build"]',
      JSON.stringify({ jobId: 'job_old' }),
    )
    const previous = route
    route = (url, init) =>
      url.endsWith('/twins/build-job')
        ? json({ ...queued, jobId: 'job_new' })
        : url.endsWith('/jobs/job_old')
          ? json({ ...done, jobId: 'job_old' })
          : previous(url, init)
    mount(<TwinAnalysis />)
    expect(
      await screen.findByRole('heading', { name: '분석 순서를 기다리고 있어요' }),
    ).toBeInTheDocument()
    expect(requests.some((r) => r.url.endsWith('/jobs/job_old'))).toBe(false)
  })
  it('keeps six unknown steps and no intake when no authenticated scope exists', () => {
    useSession.setState({ user: null, accessToken: null })
    mount(<TwinAnalysis />)
    expect(screen.getAllByRole('listitem')).toHaveLength(6)
    expect(screen.queryByRole('button', { name: '분석 시작' })).not.toBeInTheDocument()
    expect(requests).toHaveLength(0)
  })
  it('allows partial-report onward navigation to real diagnosis independently of simulation readiness', async () => {
    window.history.replaceState(null, '', '/#twin')
    mount(<PrototypeV7App />)
    const next = await screen.findByRole('button', { name: '내 가게 진단 보기' })
    expect(next).toBeEnabled()
    fireEvent.click(next)
    expect(await screen.findByText('2026-09 1일부터 분석 시점까지 관측된 돈')).toBeInTheDocument()
    expect(window.location.hash).toBe('#first')
  })
  it.each([401, 404, 503])(
    'the actual direct editor route remains closed on HTTP %i',
    async (status) => {
      const previous = route
      route = (url, init) =>
        url.includes('/twins/')
          ? json({ code: 'UNAVAILABLE', message: '조회 실패' }, status)
          : previous(url, init)
      window.history.replaceState(null, '', '/#sim-place')
      mount(<PrototypeV7App />)
      expect(await screen.findByRole('alert')).toHaveTextContent('불러오지 못')
      expect(screen.queryByText('카드를 옮기며 1년을 맞춰보세요')).not.toBeInTheDocument()
      expect(screen.queryByRole('button', { name: '결과 예시 보기' })).not.toBeInTheDocument()
    },
  )
  it('keeps history readable while its new simulation action is disabled', async () => {
    const previous = route
    route = (url, init) =>
      url.includes('/scenarios?status=')
        ? json({ content: [], page: { number: 0, size: 20, totalElements: 0, totalPages: 0 } })
        : previous(url, init)
    window.history.replaceState(null, '', '/#saved')
    mount(<PrototypeV7App />)
    expect(
      await screen.findByRole('heading', { name: '아직 저장한 계획이 없어요', level: 1 }),
    ).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /새 시뮬레이션 시작하기/ })).toBeDisabled()
  })
  it('does not block the real alerts tab while Twin retrieval fails', async () => {
    const previous = route
    route = (url, init) =>
      url.includes('/twins/')
        ? json({ code: 'TWIN_NOT_FOUND', message: '없음' }, 404)
        : previous(url, init)
    window.history.replaceState(null, '', '/#first')
    mount(<PrototypeV7App />)
    expect(await screen.findByText(/분석 자료를 불러오지 못했어요/)).toHaveAttribute(
      'role',
      'alert',
    )
    fireEvent.click(screen.getByRole('button', { name: '평소와 다른 점' }))
    expect(await screen.findByText('새로 확인할 변화 알림이 0건 있어요.')).toBeInTheDocument()
    expect(screen.queryByText('시뮬레이션을 준비하고 있어요')).not.toBeInTheDocument()
  })
  it('keeps a failed-job retry UUID through a transient failure and reload', async () => {
    const failed = {
      ...queued,
      status: 'FAILED',
      retryable: true,
      error: { code: 'TWIN_BUILD_FAILED', message: '분석 실패' },
    }
    const previous = route
    route = (url, init) =>
      url.endsWith('/retry')
        ? json({ code: 'SERVICE_UNAVAILABLE', message: '잠시 후 확인' }, 503)
        : url.endsWith('/twins/build-job') || url.endsWith('/jobs/job_1')
          ? json(failed)
          : previous(url, init)
    const first = mount(<TwinAnalysis />)
    const retry = await screen.findByRole('button', { name: '분석 다시 시도' })
    await waitFor(() => expect(retry).toBeEnabled())
    fireEvent.click(retry)
    await screen.findByRole('alert')
    const key = new Headers(requests.find((r) => r.url.endsWith('/retry'))!.init?.headers).get(
      'Idempotency-Key',
    )
    first.unmount()
    mount(<TwinAnalysis />)
    const next = await screen.findByRole('button', { name: '분석 다시 시도' })
    await waitFor(() => expect(next).toBeEnabled())
    fireEvent.click(next)
    await waitFor(() => expect(requests.filter((r) => r.url.endsWith('/retry'))).toHaveLength(2))
    expect(
      new Headers(requests.filter((r) => r.url.endsWith('/retry'))[1]!.init?.headers).get(
        'Idempotency-Key',
      ),
    ).toBe(key)
  })
  it('rejects unsafe baseline cash without substituting a rounded number', async () => {
    route = () =>
      json({
        ...baselineFixture,
        monthly: baselineFixture.monthly.map((m, i) =>
          i === 0 ? { ...m, cashIn: 9007199254740992 } : m,
        ),
      })
    await expect(twinApi.baseline(scope, 18)).rejects.toThrow('올바른 금액')
  })
  it('keeps the completed version in memory if identifier storage is denied', async () => {
    const previous = route
    route = (url, init) => (url.endsWith('/twins/build-job') ? json(done) : previous(url, init))
    const storage = vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('denied')
    })
    try {
      const first = mount(<TwinAnalysis onDone={() => {}} />)
      fireEvent.click(await screen.findByRole('button', { name: '분석 결과 보기' }))
      first.unmount()
      mount(<TwinReport />)
      await screen.findAllByText('1,234,567원')
      expect(requests.some((r) => r.url.endsWith('/twins/18'))).toBe(true)
      expect(requests.some((r) => r.url.endsWith('/twins/current'))).toBe(false)
    } finally {
      storage.mockRestore()
    }
  })

  describe('I1 live monthly detail boundary', () => {
    async function openFlow(state: 'partial' | 'failure' | 'no-session') {
      if (state === 'no-session') useSession.setState({ user: null, accessToken: null })
      if (state === 'failure') {
        const previous = route
        route = (url, init) =>
          url.includes('/twins/')
            ? json({ code: 'SERVICE_UNAVAILABLE', message: '조회 실패' }, 503)
            : previous(url, init)
      }
      window.history.replaceState(null, '', '/#first-flow')
      mount(<PrototypeV7App />)
      if (state === 'partial') await screen.findAllByText('1,234,567원')
      if (state === 'failure') await screen.findByRole('alert')
      if (state === 'no-session') await screen.findByText('로그인하고 분석할 가게를 선택해 주세요.')
    }

    it.each(['partial', 'failure', 'no-session'] as const)(
      'disables live detail after %s without replacing it with sample rows',
      async (state) => {
        await openFlow(state)
        const detail = screen.getByRole('button', { name: '자세히 확인하기' })
        expect(detail).toBeDisabled()
        expect(
          screen.getByText('선택한 분석 기준의 거래 상세는 아직 제공되지 않아요.'),
        ).toBeInTheDocument()
        fireEvent.click(detail)
        expect(window.location.hash).toBe('#first-flow')
        expect(screen.queryByText('신한카드 정산')).not.toBeInTheDocument()
        expect(screen.queryByText('15,300,000원')).not.toBeInTheDocument()
      },
    )

    it.each(['partial', 'failure', 'no-session'] as const)(
      'guards a direct monthly detail address after %s and retains return navigation',
      async (state) => {
        await openFlow(state)
        act(() => {
          window.history.replaceState(null, '', '/#month-detail')
          window.dispatchEvent(new HashChangeEvent('hashchange'))
        })
        expect(await screen.findByText('이번 달 거래 내역')).toBeInTheDocument()
        expect(
          screen.getByText('선택한 분석 기준의 거래 상세는 아직 제공되지 않아요.'),
        ).toBeInTheDocument()
        expect(screen.getAllByText('자료 부족')).toHaveLength(4)
        for (const label of ['날짜', '내역', '분류', '금액'])
          expect(screen.getByText(label)).toBeInTheDocument()
        expect(screen.getByRole('button', { name: '전체' })).toBeDisabled()
        expect(screen.queryByRole('button', { name: '수정' })).not.toBeInTheDocument()
        expect(screen.queryByText('신한카드 정산')).not.toBeInTheDocument()
        expect(screen.queryByText('15,300,000원')).not.toBeInTheDocument()
        expect(screen.queryByText('8,330,000원')).not.toBeInTheDocument()
        expect(screen.queryByText('6,970,000원')).not.toBeInTheDocument()
        fireEvent.click(screen.getByRole('button', { name: /돌아가기/ }))
        expect(window.location.hash).toBe('#first-flow')
        expect(screen.getByRole('button', { name: '자세히 확인하기' })).toBeDisabled()
      },
    )
  })
})
