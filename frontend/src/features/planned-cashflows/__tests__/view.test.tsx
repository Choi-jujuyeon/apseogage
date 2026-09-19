import { cleanup, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { afterEach, expect, it, vi } from 'vitest'
import { TransactionReview } from '@/features/transaction-review/TransactionReview'

const scope = { businessId: 'biz_1', storeId: 'str_1', contextKey: 'usr_1' }
const row = {
  plannedId: 'cfe_1',
  direction: 'OUT',
  amount: 120000,
  plannedAt: '2026-10-25',
  category: 'FIXED_OPEX',
  description: '월세',
  flowStatus: 'PLANNED',
  excluded: false,
  recurrence: {
    frequency: 'MONTHLY',
    interval: 1,
    dayOfMonth: 25,
    effectiveFrom: '2026-10-25',
    effectiveTo: null,
    invalidDayPolicy: 'LAST_CALENDAR_DAY',
  },
  createdAt: '2026-09-18T00:00:00Z',
  updatedAt: '2026-09-18T00:00:00Z',
}
const transactionList = {
  content: [],
  page: { number: 0, size: 20, totalElements: 0, totalPages: 0, hasNext: false },
  summary: { totalIn: 0, totalOut: 0, unclassifiedCount: 0 },
}
function mount() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <TransactionReview scope={scope} />
    </QueryClientProvider>,
  )
}
function network(planned: unknown[] = [row]) {
  return vi.fn((url: RequestInfo | URL, init?: RequestInit) => {
    if (String(url).includes('planned-cashflows')) return Response.json(planned)
    if (String(url).includes('classification-rules'))
      return Response.json({
        content: [],
        page: { number: 0, size: 20, totalElements: 0, totalPages: 0 },
      })
    if (init?.method === 'PATCH')
      return Response.json({
        transactionId: 'cfe_1',
        category: null,
        classificationSource: 'USER_INPUT',
        excluded: true,
        appliedScope: 'THIS_ONLY',
        affectedTransactionCount: 1,
        createdRule: null,
        memo: null,
        twinRebuildRequired: true,
        oneTime: true,
      })
    return Response.json(transactionList)
  })
}
afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

it('enters planned management, shows honest calculation warning and empty/list/retry states, and returns', async () => {
  let reads = 0
  const fetcher = network([])
  vi.stubGlobal(
    'fetch',
    vi.fn((url: RequestInfo | URL, init?: RequestInit) => {
      if (String(url).includes('planned-cashflows') && ++reads === 1)
        return Response.json({ code: 'FAIL', message: '잠시 후', requestId: 'r' }, { status: 503 })
      return fetcher(url, init)
    }),
  )
  mount()
  const user = userEvent.setup()
  await user.click(screen.getByRole('button', { name: '예정 수입·지출 관리' }))
  expect(
    screen.getByText(/단건·매월 예정은 새 분석을 만들고 가정을 확인한 뒤 12개월 예상 계산에 반영/),
  ).toBeInTheDocument()
  expect(screen.getByText(/저장은 분석 완료를 뜻하지 않습니다/)).toBeInTheDocument()
  expect(screen.getByText(/과거 분석 결과는 유지/)).toBeInTheDocument()
  expect(screen.getByText(/기존 비용과 중복되는 예정 지출은 확인이 필요/)).toBeInTheDocument()
  await user.click(await screen.findByRole('button', { name: '다시 시도' }))
  expect(await screen.findByText(/등록된 예정 수입·지출이 없습니다/)).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: /거래 확인으로 돌아가기/ }))
  expect(screen.getByRole('heading', { name: '분류한 거래 확인하기' })).toBeInTheDocument()
})

it('refetches visible transaction rows on return after planned exclusion and hides the old list while loading', async () => {
  const planned = { ...row, plannedAt: '2026-09-01', recurrence: null }
  const visible = {
    eventId: 'cfe_1',
    eventType: 'USER_PLANNED',
    direction: 'OUT',
    amount: 120000,
    status: 'PLANNED',
    occurredAt: null,
    expectedAt: '2026-09-01T00:00:00+09:00',
    category: 'FIXED_OPEX',
    counterparty: null,
    memo: '확인용 예정',
    sourceType: 'USER',
    sourceId: null,
    recurringPatternId: null,
    confidence: null,
    classificationSource: 'USER_INPUT',
    needsReview: false,
    excluded: false,
    twinVersion: null,
    oneTime: true,
  }
  let transactionReads = 0
  let resolveReadback: ((response: Response) => void) | undefined
  const fetcher = network([planned])
  vi.stubGlobal(
    'fetch',
    vi.fn((url: RequestInfo | URL, init?: RequestInit) => {
      if (String(url).includes('/transactions?')) {
        transactionReads++
        if (transactionReads === 1)
          return Response.json({
            content: [visible],
            page: { number: 0, size: 20, totalElements: 1, totalPages: 1, hasNext: false },
            summary: { totalIn: 0, totalOut: 120000, unclassifiedCount: 0 },
          })
        return new Promise<Response>((resolve) => {
          resolveReadback = resolve
        })
      }
      return fetcher(url, init)
    }),
  )
  mount()
  const user = userEvent.setup()
  expect(await screen.findByText('확인용 예정')).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: '예정 수입·지출 관리' }))
  await user.click(await screen.findByRole('button', { name: '분석 제외' }))
  await user.click(
    within(screen.getByRole('alertdialog')).getByRole('button', { name: '제외 확인' }),
  )
  const exclusionNotice = await screen.findByText(/분석 제외 상태를 저장했습니다/)
  expect(exclusionNotice).toHaveTextContent(/새 분석을 만들고 가정을 확인/)
  await user.click(screen.getByRole('button', { name: /거래 확인으로 돌아가기/ }))
  await waitFor(() => expect(transactionReads).toBe(2))
  expect(screen.queryByText('확인용 예정')).not.toBeInTheDocument()
  expect(screen.getByText('거래를 불러오는 중입니다.')).toBeInTheDocument()
  resolveReadback?.(Response.json(transactionList))
  expect(await screen.findByText('현재 조건에 해당하는 거래가 없습니다.')).toBeInTheDocument()
})

it('preserves a failed create draft and reuses its UUID only for identical normalized input, then rereads', async () => {
  let post = 0
  let reads = 0
  const fetcher = network([])
  const spy = vi.fn((url: RequestInfo | URL, init?: RequestInit) => {
    if (String(url).includes('planned-cashflows')) {
      if (init?.method === 'POST') {
        post++
        return post === 1
          ? Promise.reject(new TypeError('network'))
          : Response.json(row, { status: 201 })
      }
      reads++
      return Response.json(reads > 1 ? [row] : [])
    }
    return fetcher(url, init)
  })
  vi.stubGlobal('fetch', spy)
  mount()
  const user = userEvent.setup()
  await user.click(screen.getByRole('button', { name: '예정 수입·지출 관리' }))
  await user.click(screen.getByRole('button', { name: '예정 등록' }))
  const dialog = screen.getByRole('dialog')
  expect(dialog).toHaveAccessibleDescription(/새 분석을 만들고 가정을 확인/)
  await user.type(within(dialog).getByLabelText('금액 (원)'), '120000')
  await user.type(within(dialog).getByLabelText('예정일'), '2026-10-25')
  await user.click(within(dialog).getByRole('button', { name: '저장' }))
  expect(await within(dialog).findByText(/자동 재시도하지 않았습니다/)).toBeInTheDocument()
  expect(within(dialog).getByLabelText('금액 (원)')).toHaveValue(120000)
  await user.click(within(dialog).getByRole('button', { name: '저장' }))
  const saveNotice = await screen.findByText(/저장했습니다/)
  expect(saveNotice).toHaveTextContent(/새 분석을 만들고 가정을 확인/)
  expect(saveNotice).toHaveTextContent(/저장은 분석 완료를 뜻하지 않습니다/)
  expect(reads).toBeGreaterThan(1)
  const posts = spy.mock.calls.filter(([, init]) => init?.method === 'POST')
  const keys = posts.map(([, init]) => new Headers(init?.headers).get('Idempotency-Key'))
  expect(keys[0]).toMatch(/^[0-9a-f-]{36}$/)
  expect(keys[1]).toBe(keys[0])
})

it('edits the full recurring record into a single event and confirms before deletion', async () => {
  const fetcher = network()
  const spy = vi.fn((url: RequestInfo | URL, init?: RequestInit) => {
    if (String(url).includes('planned-cashflows') && init?.method === 'PATCH')
      return Response.json({ ...row, recurrence: null })
    if (String(url).includes('planned-cashflows') && init?.method === 'DELETE')
      return new Response(null, { status: 204 })
    return fetcher(url, init)
  })
  vi.stubGlobal('fetch', spy)
  mount()
  const user = userEvent.setup()
  await user.click(screen.getByRole('button', { name: '예정 수입·지출 관리' }))
  await user.click(await screen.findByRole('button', { name: '수정' }))
  const dialog = screen.getByRole('dialog')
  expect(within(dialog).getByLabelText('반복')).toHaveValue('MONTHLY')
  expect(within(dialog).getByLabelText('매월 며칠')).toHaveValue(25)
  await user.selectOptions(within(dialog).getByLabelText('반복'), 'SINGLE')
  await user.click(within(dialog).getByRole('button', { name: '저장' }))
  await waitFor(() =>
    expect(spy.mock.calls.some(([, init]) => init?.method === 'PATCH')).toBe(true),
  )
  const patch = spy.mock.calls.find(([, init]) => init?.method === 'PATCH')![1]!
  expect(JSON.parse(patch.body as string)).toEqual({
    direction: 'OUT',
    amount: 120000,
    plannedAt: '2026-10-25',
    category: 'FIXED_OPEX',
    description: '월세',
    recurrence: null,
  })
  await user.click(await screen.findByRole('button', { name: '삭제' }))
  expect(spy.mock.calls.some(([, init]) => init?.method === 'DELETE')).toBe(false)
  await user.click(
    within(screen.getByRole('alertdialog')).getByRole('button', { name: '삭제 확인' }),
  )
  await waitFor(() =>
    expect(spy.mock.calls.some(([, init]) => init?.method === 'DELETE')).toBe(true),
  )
})

it('reports referenced deletion and unavailable common-row exclusion without falsely claiming success', async () => {
  const fetcher = network()
  vi.stubGlobal(
    'fetch',
    vi.fn((url: RequestInfo | URL, init?: RequestInit) => {
      if (init?.method === 'DELETE')
        return Response.json(
          { code: 'PLANNED_CASHFLOW_REFERENCED', message: 'referenced', requestId: 'r' },
          { status: 409 },
        )
      if (init?.method === 'PATCH')
        return Response.json(
          { code: 'RESOURCE_NOT_FOUND', message: 'not found', requestId: 'r' },
          { status: 404 },
        )
      return fetcher(url, init)
    }),
  )
  mount()
  const user = userEvent.setup()
  await user.click(screen.getByRole('button', { name: '예정 수입·지출 관리' }))
  await user.click(await screen.findByRole('button', { name: '삭제' }))
  await user.click(
    within(screen.getByRole('alertdialog')).getByRole('button', { name: '삭제 확인' }),
  )
  expect(
    await screen.findByText(/사업장 공용 항목은 현재 매장 화면에서 제외할 수 없습니다/),
  ).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: '분석 제외' }))
  await user.click(
    within(screen.getByRole('alertdialog')).getByRole('button', { name: '제외 확인' }),
  )
  expect(await screen.findByText(/현재 매장에서 변경할 수 없는 항목입니다/)).toBeInTheDocument()
})

it('uses TX-02 THIS_ONLY to exclude and restore a planned row, then rereads planned list', async () => {
  let excluded = false
  let reads = 0
  const fetcher = network()
  const spy = vi.fn((url: RequestInfo | URL, init?: RequestInit) => {
    if (String(url).includes('planned-cashflows')) {
      reads++
      return Response.json([{ ...row, excluded }])
    }
    if (String(url).includes('/transactions/cfe_1') && init?.method === 'PATCH') {
      excluded = !excluded
      return Response.json({
        transactionId: 'cfe_1',
        category: null,
        classificationSource: 'USER_INPUT',
        excluded,
        appliedScope: 'THIS_ONLY',
        affectedTransactionCount: 1,
        createdRule: null,
        memo: null,
        twinRebuildRequired: true,
      })
    }
    return fetcher(url, init)
  })
  vi.stubGlobal('fetch', spy)
  mount()
  const user = userEvent.setup()
  await user.click(screen.getByRole('button', { name: '예정 수입·지출 관리' }))
  await user.click(await screen.findByRole('button', { name: '분석 제외' }))
  await user.click(
    within(screen.getByRole('alertdialog')).getByRole('button', { name: '제외 확인' }),
  )
  await user.click(await screen.findByRole('button', { name: '제외 복원' }))
  await user.click(
    within(screen.getByRole('alertdialog')).getByRole('button', { name: '복원 확인' }),
  )
  const patches = spy.mock.calls.filter(([, init]) => init?.method === 'PATCH')
  expect(patches.map(([url]) => String(url))).toEqual([
    '/api/v1/businesses/biz_1/stores/str_1/transactions/cfe_1',
    '/api/v1/businesses/biz_1/stores/str_1/transactions/cfe_1',
  ])
  expect(patches.map(([, init]) => JSON.parse(init!.body as string))).toEqual([
    { excluded: true, excludeReason: 'OTHER', applyScope: 'THIS_ONLY' },
    { excluded: false, applyScope: 'THIS_ONLY' },
  ])
  await waitFor(() => expect(reads).toBeGreaterThanOrEqual(3))
})

it('does not surface a late write result after user and store scope switch', async () => {
  let resolvePost: ((response: Response) => void) | undefined
  const fetcher = network([])
  vi.stubGlobal(
    'fetch',
    vi.fn((url: RequestInfo | URL, init?: RequestInit) => {
      if (init?.method === 'POST')
        return new Promise<Response>((resolve) => {
          resolvePost = resolve
        })
      return fetcher(url, init)
    }),
  )
  const view = mount()
  const user = userEvent.setup()
  await user.click(screen.getByRole('button', { name: '예정 수입·지출 관리' }))
  await user.click(screen.getByRole('button', { name: '예정 등록' }))
  await user.type(screen.getByLabelText('금액 (원)'), '100')
  await user.type(screen.getByLabelText('예정일'), '2026-10-25')
  await user.click(screen.getByRole('button', { name: '저장' }))
  expect(screen.getByRole('button', { name: '저장' })).toBeDisabled()
  const otherClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  view.rerender(
    <QueryClientProvider client={otherClient}>
      <TransactionReview scope={{ ...scope, contextKey: 'usr_2', storeId: 'str_2' }} />
    </QueryClientProvider>,
  )
  resolvePost?.(Response.json(row, { status: 201 }))
  await waitFor(() => expect(screen.queryByText(/저장했습니다/)).not.toBeInTheDocument())
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})

it('does not double-submit while pending and changes create UUID after editing a failed draft', async () => {
  let resolveFirst: ((response: Response) => void) | undefined
  let posts = 0
  const fetcher = network([])
  const spy = vi.fn((url: RequestInfo | URL, init?: RequestInit) => {
    if (init?.method === 'POST') {
      posts++
      if (posts === 1)
        return new Promise<Response>((resolve) => {
          resolveFirst = resolve
        })
      return Response.json(row, { status: 201 })
    }
    return fetcher(url, init)
  })
  vi.stubGlobal('fetch', spy)
  mount()
  const user = userEvent.setup()
  await user.click(screen.getByRole('button', { name: '예정 수입·지출 관리' }))
  await user.click(screen.getByRole('button', { name: '예정 등록' }))
  await user.type(screen.getByLabelText('금액 (원)'), '100')
  await user.type(screen.getByLabelText('예정일'), '2026-10-25')
  await user.dblClick(screen.getByRole('button', { name: '저장' }))
  expect(posts).toBe(1)
  expect(screen.getByRole('button', { name: '닫기' })).toBeDisabled()
  resolveFirst?.(
    Response.json({ code: 'TEMP', message: 'failed', requestId: 'r' }, { status: 503 }),
  )
  await screen.findByText(/자동 재시도하지 않았습니다/)
  await user.clear(screen.getByLabelText('금액 (원)'))
  await user.type(screen.getByLabelText('금액 (원)'), '200')
  await user.click(screen.getByRole('button', { name: '저장' }))
  const keys = spy.mock.calls
    .filter(([, init]) => init?.method === 'POST')
    .map(([, init]) => new Headers(init?.headers).get('Idempotency-Key'))
  expect(keys).toHaveLength(2)
  expect(keys[1]).not.toBe(keys[0])
})
