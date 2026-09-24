import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { PrototypeV7App } from './PrototypeV7App'
import { LiveScenarioEditor } from '@/features/scenario-draft/LiveScenarioEditor'
import { twinApi } from '@/features/twin/api'

const twinState = vi.hoisted(() => ({ current: {} as Record<string, unknown> }))

vi.mock('@/features/scenario-draft/useLiveScenario', () => ({
  useLiveScenario: () => ({
    draft: { scenarioId: 'saved', scenarioVersion: 1, name: '이전 계획', twinVersion: 3, cards: [] },
    loading: false,
    dismiss: vi.fn(),
  }),
}))

vi.mock('@/features/twin/useTwin', () => ({
  useTwin: () => twinState.current,
}))
vi.mock('@/features/simulation-history', () => ({
  PrototypeHistory: ({ onNew }: { onNew?: () => void }) =>
    <button disabled={!onNew} onClick={onNew}>새 시뮬레이션 만들기</button>,
}))
beforeEach(() => {
  window.scrollTo = vi.fn()
  twinState.current = { simulationReady: false, loading: true, scope: undefined }
})
afterEach(() => { cleanup(); window.history.replaceState(null, '', '/') })

it('keeps restored drafts while exposing preparation from simulation intro', () => {
  render(<QueryClientProvider client={new QueryClient()}>
    <LiveScenarioEditor view="sim-intro" onGo={vi.fn()}
      scope={{ userId: 'u', businessId: 'b', storeId: 's' }}
      twinVersion={3} months={[]} simulationReady={false} />
  </QueryClientProvider>)
  expect(screen.getByText('이전 계획 · 저장된 초안')).toBeVisible()
  expect(screen.getByText('분석 자료를 확인하고 있어요.')).toBeVisible()
})

it.each([
  ['dash-plan', '다른 계획 만들기'],
  ['saved', '새 시뮬레이션 만들기'],
  ['sim-empty', '시뮬레이션 돌려보기'],
])('allows %s entry while readiness is unresolved and displays preparation', async (route, label) => {
  window.history.replaceState(null, '', `/#${route}`)
  render(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
    <PrototypeV7App />
  </QueryClientProvider>)
  const button = screen.getByRole('button', { name: label })
  expect(button).toBeEnabled()
  await userEvent.setup().click(button)
  expect(window.location.hash).toBe('#sim-intro')
  expect(screen.getByText('분석 자료를 확인하고 있어요.')).toBeVisible()
  expect(screen.queryByRole('button', { name: '계획 시작' })).not.toBeInTheDocument()
})

it('offers optional automatic evidence editing on the actual ready simulation route', async () => {
  const save = vi.spyOn(twinApi, 'saveAssumptions')
  twinState.current = {
    scope: { userId: 'u', businessId: 'b', storeId: 's' },
    data: {
      twin: { twinVersion: 3, baseDate: '2026-09-16' },
      baseline: {
        twinVersion: 3,
        minimumReserveAmount: 3000,
        monthly: [],
        estimationProvenance: {
          inputVersion: 3,
          origin: 'SYSTEM_ESTIMATED',
          scheduleMode: 'SOURCE_DOCUMENTED',
          evidence: [],
        },
        forecastBasis: { dataProvenance: { testDataBased: true, kinds: ['TEST_FIXTURE'], datasets: [] } },
      },
    },
    simulationReady: true,
    loading: false,
    selectVersion: vi.fn(),
  }
  window.history.replaceState(null, '', '/#sim-intro')
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  const route = () => <QueryClientProvider client={client}>
    <PrototypeV7App />
  </QueryClientProvider>
  const view = render(route())

  expect(screen.getByRole('button', { name: /카드 고르러 가기/ })).toBeEnabled()
  expect(screen.getByText(/최근 자료를 바탕으로 기본 예상을 만들었어요/)).toBeVisible()
  expect(screen.getByText(/테스트 자료 기반/)).toBeVisible()
  await userEvent.setup().click(screen.getByRole('button', { name: '예상 근거·가정 수정' }))
  expect(screen.getByRole('dialog', { name: '기본 예상 가정 확인' })).toBeVisible()
  expect(screen.getByText('원본 지급 일정을 사용하고 있어요')).toBeVisible()
  expect(screen.queryByLabelText('입력한 가정을 확인했어요')).not.toBeInTheDocument()
  await userEvent.setup().click(screen.getByRole('button', { name: '닫기' }))
  await userEvent.setup().click(screen.getByRole('button', { name: '예상 근거·가정 수정' }))
  twinState.current = {
    ...twinState.current,
    scope: { userId: 'u', businessId: 'other', storeId: 'other-store' },
    data: {
      ...twinState.current.data as object,
      twin: { twinVersion: 4, baseDate: '2026-09-16' },
    },
  }
  view.rerender(route())
  expect(screen.queryByRole('dialog', { name: '기본 예상 가정 확인' })).not.toBeInTheDocument()
  await userEvent.setup().click(screen.getByRole('button', { name: /카드 고르러 가기/ }))
  expect(window.location.hash).toBe('#sim-pick')
  expect(save).not.toHaveBeenCalled()
  save.mockRestore()
})

it('keeps ready user-confirmed assumptions editable without calling them automatic', () => {
  twinState.current = {
    scope: { userId: 'u', businessId: 'b', storeId: 's' },
    data: {
      twin: { twinVersion: 4, baseDate: '2026-09-16', assumptions: {} },
      baseline: { twinVersion: 4, minimumReserveAmount: 3000, monthly: [] },
    },
    simulationReady: true,
    loading: false,
    selectVersion: vi.fn(),
  }
  window.history.replaceState(null, '', '/#sim-intro')
  render(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
    <PrototypeV7App />
  </QueryClientProvider>)
  expect(screen.getByRole('button', { name: '예상 근거·가정 수정' })).toBeEnabled()
  expect(screen.queryByText(/최근 자료를 바탕으로 기본 예상을 만들었어요/)).not.toBeInTheDocument()
  expect(screen.getByText(/사용자가 확인한 조건/)).toBeVisible()
})

it('shows Twin load errors and retry on the actual simulation route', async () => {
  const refresh = vi.fn()
  twinState.current = {
    scope: { userId: 'u', businessId: 'b', storeId: 's' },
    data: undefined,
    simulationReady: false,
    loading: false,
    error: new Error('network'),
    refresh,
  }
  window.history.replaceState(null, '', '/#sim-intro')
  render(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
    <PrototypeV7App />
  </QueryClientProvider>)
  expect(screen.getByRole('alert')).toHaveTextContent('분석 자료를 불러오지 못했어요')
  await userEvent.setup().click(screen.getByRole('button', { name: '다시 불러오기' }))
  expect(refresh).toHaveBeenCalledOnce()
  expect(screen.queryByRole('button', { name: '예상 근거·가정 수정' })).not.toBeInTheDocument()
})
