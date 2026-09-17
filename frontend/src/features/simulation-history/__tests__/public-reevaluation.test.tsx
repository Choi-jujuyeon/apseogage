import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { PublicReevaluation } from '../PublicReevaluation'
import { HistoryScreen } from '../HistoryScreen'
import { demoHistory } from '../sample'
import { twinApi } from '@/features/twin/api'
import { submitPublicReevaluation } from '../public-lifecycle-api'
vi.mock('@/features/twin/api', () => ({ twinApi: { current: vi.fn() } }))
vi.mock('../public-lifecycle-api', () => ({
  submitPublicReevaluation: vi.fn(),
  reevaluationJobAdapter: vi.fn(() => ({})),
}))
const jobState = vi.hoisted(() => ({ status: 'QUEUED', retryable: false }))
vi.mock('@/features/job-status/useJobStatus', () => ({
  useJobStatus: () => ({ job: jobState, readError: null, retryError: null }),
}))
const scope = { userId: 'usr_own', businessId: 'biz_own', storeId: 'str_own' }
const plan = () => ({
  ...structuredClone(demoHistory.plans[1]!),
  status: 'SAVED' as const,
  scenarioId: 'scn_01JAV8Q3M7XKPZ9WY2RTBCDEFG',
  scenarioVersion: '7',
  saved: {
    ...demoHistory.plans[1]!.saved!,
    resultId: 'res_01JAV8Q3M7XKPZ9WY2RTBCDEFG',
    scenarioVersion: '7',
  },
})
beforeEach(() => {
  jobState.status = 'QUEUED'
  sessionStorage.clear()
  vi.mocked(twinApi.current).mockResolvedValue({ simulationReady: true, twinVersion: 18 } as never)
})
afterEach(() => {
  cleanup()
  vi.resetAllMocks()
})
it('does not auto-submit on history open and retries an uncertain acceptance with the same key and Twin', async () => {
  vi.mocked(submitPublicReevaluation).mockRejectedValue(new Error('response lost'))
  render(<PublicReevaluation scope={scope} plan={plan()} onReload={vi.fn()} />)
  expect(submitPublicReevaluation).not.toHaveBeenCalled()
  await userEvent.click(screen.getByRole('button', { name: '최근 데이터로 다시 계산' }))
  await screen.findByRole('button', { name: '같은 요청 접수 확인' })
  const first = vi.mocked(submitPublicReevaluation).mock.calls[0]!
  await userEvent.click(screen.getByRole('button', { name: '같은 요청 접수 확인' }))
  await waitFor(() => expect(submitPublicReevaluation).toHaveBeenCalledTimes(2))
  expect(vi.mocked(submitPublicReevaluation).mock.calls[1]![2]).toBe(first[2])
  expect(twinApi.current).toHaveBeenCalledTimes(1)
  expect(first[1]).toMatchObject({
    scenarioVersion: 7,
    twinVersion: 18,
    sourceResultId: plan().saved.resultId,
  })
})
it('restores the uncertain key after remount instead of creating another job request', async () => {
  vi.mocked(submitPublicReevaluation).mockRejectedValue(new Error('response lost'))
  const first = render(<PublicReevaluation scope={scope} plan={plan()} onReload={vi.fn()} />)
  await userEvent.click(screen.getByRole('button', { name: '최근 데이터로 다시 계산' }))
  await screen.findByRole('button', { name: '같은 요청 접수 확인' })
  const key = vi.mocked(submitPublicReevaluation).mock.calls[0]![2]
  first.unmount()
  render(<PublicReevaluation scope={scope} plan={plan()} onReload={vi.fn()} />)
  expect(submitPublicReevaluation).toHaveBeenCalledTimes(1)
  await userEvent.click(screen.getByRole('button', { name: '같은 요청 접수 확인' }))
  await waitFor(() => expect(submitPublicReevaluation).toHaveBeenCalledTimes(2))
  expect(vi.mocked(submitPublicReevaluation).mock.calls[1]![2]).toBe(key)
})
it('renders unknown completion and amount without calling a past scheduled month executed', async () => {
  const data = structuredClone(demoHistory)
  data.isSample = false
  data.plans = [data.plans[1]!]
  data.plans[0]!.cards = data.plans[0]!.cards.map((card) => ({
    ...card,
    amount: null,
    completed: null,
  }))
  render(
    <HistoryScreen businessId={data.businessId} storeId={data.storeId} load={async () => data} />,
  )
  expect((await screen.findAllByText('완료 여부 미확인')).length).toBeGreaterThan(0)
  expect(screen.queryByText('실행함')).not.toBeInTheDocument()
})
it('shows unavailable time instead of epoch when a latest evaluation has no timestamp', async () => {
  const data = structuredClone(demoHistory)
  data.plans = [data.plans.find((p) => p.latest)!]
  data.plans[0]!.latest!.evaluatedAt = null
  render(
    <HistoryScreen businessId={data.businessId} storeId={data.storeId} load={async () => data} />,
  )
  expect((await screen.findAllByText(/계산 시각 미제공/)).length).toBeGreaterThan(0)
  expect(screen.queryByText('1월 1일')).not.toBeInTheDocument()
})
it('allows an explicit fresh request after a nonretryable terminal job without submitting automatically', async () => {
  jobState.status = 'FAILED'
  vi.mocked(submitPublicReevaluation).mockResolvedValue({
    jobId: 'job_01JAV8Q3M7XKPZ9WY2RTBCDEFG',
  } as never)
  render(<PublicReevaluation scope={scope} plan={plan()} onReload={vi.fn()} />)
  await userEvent.click(screen.getByRole('button', { name: '최근 데이터로 다시 계산' }))
  await userEvent.click(await screen.findByRole('button', { name: '새 기준으로 다시 계산 준비' }))
  expect(screen.getByRole('button', { name: '최근 데이터로 다시 계산' })).toBeEnabled()
  expect(submitPublicReevaluation).toHaveBeenCalledTimes(1)
  expect(sessionStorage.length).toBe(0)
})
