import { cleanup, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, it, vi } from 'vitest'
import { renderPrototype } from '@/app/prototype/renderPrototype'
import { LiveScenarioEditor } from '../LiveScenarioEditor'
const scope = { userId: 'usr_1', businessId: 'biz_1', storeId: 'str_1' }
const months = Array.from(
  { length: 12 },
  (_, i) => `${2026 + Math.floor((8 + i) / 12)}-${String(((8 + i) % 12) + 1).padStart(2, '0')}`,
)
const policy = {
  profileType: 'KEEP_RESERVE',
  reserveRatio: 0.3,
  basis: 'BASELINE_REVENUE',
  targetMetric: 'MONTH_END_CASH_BALANCE',
  policyVersion: 'V6_20260908',
}
const source = {
  scenarioVersion: 1,
  twinVersion: 3,
  engineVersion: 'engine-v1',
  policyVersion: policy.policyVersion,
}
const card = {
  cardId: 'card_1',
  title: '광고',
  kind: 'DECISION',
  actionType: 'ADVERTISING',
  status: 'READY',
  locked: false,
  scheduleMode: 'AUTO_PLACED',
  executionMonths: [months[0], months[2]],
  allowedMonths: months,
  runDurationMonths: 1,
  effects: [],
}
afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  sessionStorage.clear()
})
it('only stores full server approval after confirmation and reloads the actual draft', async () => {
  let version = 1
  let savedCard = { ...card }
  const writes: unknown[] = []
  const moves = [
    {
      cardId: 'card_1',
      scheduleMode: 'AUTO_PLACED',
      executionMonths: [months[1], months[3]],
      allowedMonths: months,
      runDurationMonths: 1,
    },
  ]
  const fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input)
    if (url.endsWith('/operating-profile')) return Response.json({ optimizationId: 'opt_1' })
    if (url.includes('/optimizations/'))
      return Response.json({
        optimizationId: 'opt_1',
        scenarioId: 'scn_1',
        scenarioVersion: 1,
        twinVersion: 3,
        resultState: 'BEST_IN_REDUCED',
        feasible: true,
        plans: [
          {
            planId: 'cand_1',
            perspective: 'KEEP_RESERVE',
            approval: { source, operatingPolicy: policy, moves },
          },
        ],
      })
    if (url.endsWith('/timeline')) {
      writes.push(JSON.parse(String(init?.body)))
      version++
      savedCard = { ...savedCard, executionMonths: [months[1], months[3]] }
      return Response.json({ scenarioVersion: version })
    }
    if (url.endsWith('/preview'))
      return Response.json({
        resultKind: 'PREVIEW',
        previewStatus: 'READY',
        inputVersion: version,
        scenarioVersion: version,
        twinVersion: 3,
        monthly: months.map((month) => ({ month, endingBalance: 12000, netCashFlow: 1000 })),
      })
    if (url.includes('?status=DRAFT'))
      return Response.json({
        content: [{ scenarioId: 'scn_1' }],
        page: { totalElements: 1, totalPages: 1 },
      })
    return Response.json(
      {
        scenarioId: 'scn_1',
        name: '계획',
        status: 'DRAFT',
        scenarioVersion: version,
        twinVersion: 3,
        horizonMonths: 12,
        cards: [savedCard],
        operatingPolicy: policy,
      },
      { headers: { ETag: `"${version}"` } },
    )
  })
  vi.stubGlobal('fetch', fetch)
  renderPrototype(
    <LiveScenarioEditor
      view="sim-place"
      onGo={vi.fn()}
      scope={scope}
      twinVersion={3}
      months={months}
    />,
  )
  await userEvent.click(await screen.findByRole('button', { name: /매출의 30%를 최대한 남기게/ }))
  expect(await screen.findByRole('dialog')).toBeVisible()
  expect(screen.getByText(/전체 최적을 보장하지/)).toBeVisible()
  expect(writes).toHaveLength(0)
  await userEvent.click(screen.getByRole('button', { name: '이 추천 반영하기' }))
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(writes).toEqual([{ source, operatingPolicy: policy, moves, expectedScenarioVersion: 1 }])
  expect(await screen.findByRole('button', { name: /광고 배치 1회차 · 2026-10/ })).toBeVisible()
})
it('allows explicit auto delegation over all months while keeping the chosen candidates for undo', async () => {
  const { prototypeWindow } = await import('@/shared/lib/prototype-runtime')
  const next = vi.fn()
  renderPrototype(
    <prototypeWindow.SimWhen
      picked={['card_1']}
      plans={{ card_1: { starts: [0, 2], len: 1 } }}
      liveMonths={months}
      cardLabels={{ card_1: '광고' }}
      onNext={next}
    />,
  )
  await userEvent.click(screen.getByRole('button', { name: '알아서 정해주세요' }))
  // BR-047 — 맡기면 12개월 전부가 후보라 달을 따로 고르지 않는다.
  expect(screen.getByRole('button', { name: '2026-10 후보' })).toBeDisabled()
  await userEvent.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
  expect(next).toHaveBeenCalledWith(
    expect.anything(),
    { card_1: true },
    { card_1: { starts: [0, 2], len: 1 } },
  )
})
