import { afterEach, expect, it, vi } from 'vitest'
import { loadPublicHistory } from '../public-history-api'
import { validateHistory } from '../model'
vi.mock('@/shared/api', () => ({ apiFetch: vi.fn() }))
import { apiFetch } from '@/shared/api'
const scope = { userId: 'usr_own', businessId: 'biz_own', storeId: 'str_own' }
const resultId = 'res_01JAV8Q3M7XKPZ9WY2RTBCDEFG'
const scenarioId = 'scn_01JAV8Q3M7XKPZ9WY2RTBCDEFG'
const entry = {
  scenarioId,
  name: '실제 저장 계획',
  status: 'SAVED',
  scenarioVersion: 7,
  active: false,
  savedAt: '2026-09-15T00:00:00Z',
  savedEvaluation: {
    resultId,
    twinVersion: 12,
    minimumMonthEndBalance: 550000,
    firstCashGapMonth: null,
  },
  latestReevaluation: null,
  stale: true,
  lastReevaluatedAt: null,
  cardTimeline: [
    {
      cardId: 'card_01JAV8Q3M7XKPZ9WY2RTBCDEFG',
      title: '광고',
      executionMonths: ['2026-10'],
      completed: null,
    },
  ],
}
const page = (content: unknown[], number = 0, total = content.length) => ({
  content,
  page: { number, size: 20, totalElements: total, totalPages: Math.ceil(total / 20) },
})
afterEach(() => vi.resetAllMocks())
it('reports a legacy row without saved evidence instead of failing the entire list', async () => {
  vi.mocked(apiFetch).mockImplementation(async (path) =>
    String(path).includes('status=ACTIVE') ? page([]) : page([{
      ...entry, scenarioId: 'scn_01M2PESEED0000000000SCEN01', savedAt: null,
      savedEvaluation: null, snapshotId: null,
    }]),
  )
  const data = await loadPublicHistory(scope, new AbortController().signal)
  expect(data.plans).toEqual([])
  expect(data.unavailablePlans).toBe(1)
  expect(vi.mocked(apiFetch).mock.calls).toHaveLength(2)
  validateHistory(data, scope)
})
it('joins the stored result and preserves unavailable completion, amount and calculation time', async () => {
  vi.mocked(apiFetch).mockImplementation(async (path) =>
    String(path).includes('simulation-results')
      ? {
          resultId,
          basis: { baseMonth: '2026-09', scenarioVersion: 7, twinVersion: 12 },
          monthlyRisk: { minimumMonthEndBalance: 550000, minimumMonthEndBalanceMonth: '2026-10' },
          summary: { endingBalance: 890000 },
        }
      : String(path).includes('status=ACTIVE')
        ? page([])
        : page([entry]),
  )
  const data = await loadPublicHistory(scope, new AbortController().signal)
  expect(data.isSample).toBe(false)
  expect(data.plans[0]!.cards[0]).toMatchObject({ amount: null, completed: null })
  expect(data.plans[0]!.saved?.evaluatedAt).toBeNull()
  expect(data.plans[0]!.saved?.minimumBalance).toBe(550000)
  validateHistory(data, scope)
})
it('rejects a result joined from a different scenario version', async () => {
  vi.mocked(apiFetch).mockImplementation(async (path) =>
    String(path).includes('simulation-results')
      ? {
          resultId,
          basis: { baseMonth: '2026-09', scenarioVersion: 8, twinVersion: 12 },
          monthlyRisk: { minimumMonthEndBalance: 550000, minimumMonthEndBalanceMonth: '2026-10' },
          summary: { endingBalance: 890000 },
        }
      : String(path).includes('status=ACTIVE')
        ? page([])
        : page([entry]),
  )
  await expect(loadPublicHistory(scope, new AbortController().signal)).rejects.toThrow()
})
it('never substitutes sample history on an unavailable API', async () => {
  vi.mocked(apiFetch).mockRejectedValue(new Error('offline'))
  await expect(loadPublicHistory(scope, new AbortController().signal)).rejects.toThrow('offline')
})
it('keeps valid saved results readable alongside a legacy row', async () => {
  vi.mocked(apiFetch).mockImplementation(async (path) =>
    String(path).includes('simulation-results')
      ? { resultId, basis: { baseMonth: '2026-09', scenarioVersion: 7, twinVersion: 12 },
          monthlyRisk: { minimumMonthEndBalance: 550000, minimumMonthEndBalanceMonth: '2026-10' },
          summary: { endingBalance: 890000 } }
      : String(path).includes('status=ACTIVE') ? page([])
        : page([entry, { ...entry, scenarioId: 'scn_01M2PESEED0000000000SCEN01', savedAt: null,
            savedEvaluation: null, snapshotId: null }]),
  )
  const data = await loadPublicHistory(scope, new AbortController().signal)
  expect(data.plans).toHaveLength(1)
  expect(data.plans[0]!.saved!.endingBalance).toBe(890000)
  expect(data.unavailablePlans).toBe(1)
  validateHistory(data, scope)
})
it('still rejects a broken result on an otherwise saved row', async () => {
  vi.mocked(apiFetch).mockImplementation(async path => String(path).includes('status=ACTIVE') ? page([])
    : page([{ ...entry, savedEvaluation: null }]))
  await expect(loadPublicHistory(scope, new AbortController().signal)).rejects.toThrow()
})
it('retains a stored unplaced card without inventing an execution month', async () => {
  vi.mocked(apiFetch).mockImplementation(async (path) =>
    String(path).includes('simulation-results')
      ? {
          resultId,
          basis: { baseMonth: '2026-09', scenarioVersion: 7, twinVersion: 12 },
          monthlyRisk: { minimumMonthEndBalance: 550000, minimumMonthEndBalanceMonth: '2026-10' },
          summary: { endingBalance: 890000 },
        }
      : String(path).includes('status=ACTIVE')
        ? page([])
        : page([{ ...entry, cardTimeline: [{ ...entry.cardTimeline[0]!, executionMonths: [] }] }]),
  )
  const data = await loadPublicHistory(scope, new AbortController().signal)
  validateHistory(data, scope)
  expect(data.plans[0]!.cards[0]!.executionMonths).toEqual([])
})
