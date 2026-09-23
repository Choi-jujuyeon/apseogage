import { cleanup, render, screen } from '@testing-library/react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { afterEach, expect, it, vi } from 'vitest'
import '@/entities/prototype-data'
import '@/pages'
import { twinApi } from '@/features/twin/api'
import { LiveScenarioEditor } from '../LiveScenarioEditor'

const dismiss = () => {}
vi.mock('../useLiveScenario', () => ({
  useLiveScenario: () => ({
    draft: { scenarioId: 'scn_1', scenarioVersion: 1, twinVersion: 2, cards: [], operatingPolicy: null },
    loading: false, busy: false,
    // 편집기가 단계를 옮길 때마다 부른다. 실제 훅과 같이 참조가 안정적이어야 효과가 매 렌더 돌지 않는다.
    dismiss,
  }),
}))
afterEach(() => { cleanup(); vi.restoreAllMocks() })
const scope = { userId: 'usr_1', businessId: 'biz_1', storeId: 'str_1' }
const baseline = (version: number, revenue: number) => ({
  twinVersion: version, minimumReserveAmount: 5000000,
  monthly: Array.from({ length: 12 }, (_, i) => ({
    month: `2026-${String(i + 1).padStart(2, '0')}`,
    revenue, dataStatus: { revenue: 'AVAILABLE' },
  })),
})
function open() {
  return render(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
    <LiveScenarioEditor scope={scope} view="sim-type" onGo={() => {}} twinVersion={3}
      months={[]} baseline={baseline(3, 90000000) as never} />
  </QueryClientProvider>)
}
it('과거 초안은 최신 매출 대신 초안 Twin의 매출과 최소 잔액을 표시한다', async () => {
  const read = vi.spyOn(twinApi, 'baseline').mockResolvedValue(baseline(2, 10000000) as never)
  open()
  expect(await screen.findByText('평균 500만원')).toBeInTheDocument()
  expect(screen.queryByText('평균 2,700만원')).not.toBeInTheDocument()
  expect(read).toHaveBeenCalledWith(scope, 2, expect.any(AbortSignal))
})
it('과거 기준 조회 실패 시 최신 매출로 대체하지 않는다', async () => {
  vi.spyOn(twinApi, 'baseline').mockRejectedValue(new Error('unavailable'))
  open()
  expect(await screen.findByText('자료 부족')).toBeInTheDocument()
  expect(screen.queryByText('평균 2,700만원')).not.toBeInTheDocument()
})
